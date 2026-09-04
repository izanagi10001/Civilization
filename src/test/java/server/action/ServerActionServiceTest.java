package server.action;

import model.entity.OwnerId;
import model.resources.ResourceType;
import org.junit.jupiter.api.Test;
import protocol.message.ActionRequest;
import protocol.message.ActionResponse;
import protocol.message.ErrorResponse;
import protocol.message.MessageEnvelope;
import protocol.message.MessageFactory;
import server.concurrent.AuthoritativeMatchCoordinator;
import server.concurrent.CommandExecution;
import server.concurrent.DispatchReport;
import server.identity.ConnectionIdentityRegistry;
import server.network.ConnectionId;
import server.network.OutboundMessage;
import server.validation.ActionPointRule;
import server.validation.ActionValidationCode;
import server.validation.ActiveTurnRule;
import server.validation.OwnedEntityRule;
import server.validation.PermissionRule;
import server.validation.ResourceAvailabilityRule;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerActionServiceTest {
    @Test
    void unauthenticatedConnectionIsRejectedWithoutMutation() {
        Fixture fixture = new Fixture(false);
        MessageEnvelope<ActionRequest> request = fixture.request("BUILD_FARM",
                Map.of("builderId", "builder-1"));

        CommandExecution<ActionDecision> result = fixture.service.handle(fixture.connection, request);

        fixture.assertRejected(result, request, ActionValidationCode.AUTHENTICATION_REQUIRED);
        assertTrue(fixture.lastError().retryable());
    }

    @Test
    void clientCannotClaimAnyPlayerOwnerOrConnectionIdentity() {
        for (String forged : List.of("playerId", "owner_id", "connection-id", "authenticatedPlayerId")) {
            Fixture fixture = new Fixture(true);
            MessageEnvelope<ActionRequest> request = fixture.request("BUILD_FARM",
                    Map.of("builderId", "builder-1", forged, OwnerId.create().toString()));

            CommandExecution<ActionDecision> result = fixture.service.handle(fixture.connection, request);

            fixture.assertRejected(result, request, ActionValidationCode.FORGED_IDENTITY);
            assertEquals(forged, fixture.lastError().details().get("argument"));
        }
    }

    @Test
    void ownershipTurnActionPointsResourcesAndPermissionRejectPrecisely() {
        Fixture wrongTurn = new Fixture(true);
        wrongTurn.state.activePlayer = OwnerId.create();
        wrongTurn.assertRejected(ActionValidationCode.NOT_ACTIVE_PLAYER);

        Fixture foreignEntity = new Fixture(true);
        foreignEntity.state.owners.put("builder-1", OwnerId.create());
        foreignEntity.assertRejected(ActionValidationCode.NOT_OWNER);

        Fixture missingEntity = new Fixture(true);
        missingEntity.state.owners.clear();
        missingEntity.assertRejected(ActionValidationCode.ENTITY_NOT_FOUND);

        Fixture noActionPoints = new Fixture(true);
        noActionPoints.state.actionPoints.put("builder-1", 0);
        noActionPoints.assertRejected(ActionValidationCode.INSUFFICIENT_ACTION_POINTS);

        Fixture noResources = new Fixture(true);
        noResources.state.resources.get(noResources.player).put(ResourceType.WOOD, 2);
        noResources.assertRejected(ActionValidationCode.INSUFFICIENT_RESOURCES,
                Map.of("builderId", "builder-1", "woodCost", "0"));
        assertEquals("2/3", noResources.lastError().details().get("WOOD"));

        Fixture denied = new Fixture(true);
        denied.state.buildingAllowed = false;
        denied.assertRejected(ActionValidationCode.ACTION_NOT_PERMITTED);
    }

    @Test
    void acceptedActionUsesConnectionIdentityAndReturnsCorrelatedResponse() {
        Fixture fixture = new Fixture(true);
        MessageEnvelope<ActionRequest> request = fixture.request("BUILD_FARM",
                Map.of("builderId", "builder-1"));

        CommandExecution<ActionDecision> result = fixture.service.handle(fixture.connection, request);

        assertTrue(result.result().accepted());
        assertTrue(result.stateChanged());
        assertEquals(1, result.revision());
        assertEquals(1, fixture.state.successfulActions);
        assertEquals(0, fixture.state.actionPoints.get("builder-1"));
        assertEquals(7, fixture.state.resources.get(fixture.player).get(ResourceType.WOOD));
        ActionResponse response = (ActionResponse) fixture.lastOutbound().message().payload();
        assertEquals("BUILD_FARM", response.action());
        assertEquals("BUILT", response.resultCode());
        assertEquals(request.messageId(), fixture.lastOutbound().message().correlation().orElseThrow());
    }

    @Test
    void validationAndMutationShareOneLockSoLastActionPointCannotBeDoubleSpent() throws Exception {
        Fixture fixture = new Fixture(true);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        Callable<CommandExecution<ActionDecision>> call = () -> {
            ready.countDown();
            assertTrue(release.await(2, TimeUnit.SECONDS));
            return fixture.service.handle(fixture.connection,
                    fixture.request("BUILD_FARM", Map.of("builderId", "builder-1")));
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<CommandExecution<ActionDecision>> first = executor.submit(call);
            Future<CommandExecution<ActionDecision>> second = executor.submit(call);
            assertTrue(ready.await(2, TimeUnit.SECONDS));
            release.countDown();

            List<CommandExecution<ActionDecision>> results = List.of(first.get(), second.get());

            assertEquals(1, results.stream().filter(result -> result.result().accepted()).count());
            assertEquals(1, results.stream().filter(result -> !result.result().accepted()).count());
            assertEquals(1, fixture.state.successfulActions);
            assertEquals(1, fixture.coordinator.currentRevision());
            assertEquals(0, fixture.state.actionPoints.get("builder-1"));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void unknownActionIsRejectedWithItsExactProtocolCode() {
        Fixture fixture = new Fixture(true);
        MessageEnvelope<ActionRequest> request = fixture.request("CHEAT_WIN", Map.of());

        CommandExecution<ActionDecision> result = fixture.service.handle(fixture.connection, request);

        fixture.assertRejected(result, request, ActionValidationCode.UNKNOWN_ACTION);
        assertEquals("CHEAT_WIN", fixture.lastError().details().get("action"));
    }

    private static final class Fixture {
        private final OwnerId player = OwnerId.create();
        private final ConnectionId connection = ConnectionId.create();
        private final SecuredState state = new SecuredState(player);
        private final ConnectionIdentityRegistry identities = new ConnectionIdentityRegistry();
        private final List<OutboundMessage> outbound = new CopyOnWriteArrayList<>();
        private final AuthoritativeMatchCoordinator<SecuredState, OutboundMessage> coordinator =
                new AuthoritativeMatchCoordinator<>(state, messages -> {
                    outbound.addAll(messages);
                    return DispatchReport.complete(messages.size());
                });
        private final ServerActionService<SecuredState> service;

        private Fixture(boolean authenticated) {
            if (authenticated) identities.authenticate(connection, player);
            ServerActionDefinition<SecuredState> buildFarm = new ServerActionDefinition<>(
                    "BUILD_FARM",
                    List.of(
                            new ActiveTurnRule<>(current -> current.activePlayer),
                            new OwnedEntityRule<>("builderId",
                                    (current, entityId) -> java.util.Optional.ofNullable(
                                            current.owners.get(entityId))),
                            new ActionPointRule<>("builderId", 1,
                                    (current, entityId) -> current.actionPoints.getOrDefault(entityId, 0)),
                            new ResourceAvailabilityRule<>(Map.of(ResourceType.WOOD, 3),
                                    (current, owner, resource) -> current.resources
                                            .getOrDefault(owner, new EnumMap<>(ResourceType.class))
                                            .getOrDefault(resource, 0)),
                            new PermissionRule<>((current, action) -> current.buildingAllowed,
                                    "Building is not permitted on the selected hex.")
                    ),
                    (current, action) -> {
                        String builderId = action.argument("builderId").orElseThrow();
                        current.actionPoints.compute(builderId, (ignored, points) -> points - 1);
                        current.resources.get(action.playerId()).compute(ResourceType.WOOD,
                                (ignored, amount) -> amount - 3);
                        current.successfulActions++;
                        return ActionMutationResult.changed("BUILT", Map.of("building", "FARM"));
                    });
            service = new ServerActionService<>(identities,
                    new ServerActionRegistry<>(List.of(buildFarm)), coordinator);
        }

        private MessageEnvelope<ActionRequest> request(String action, Map<String, String> arguments) {
            return new MessageFactory().actionRequest(new ActionRequest(action, arguments));
        }

        private void assertRejected(ActionValidationCode code) {
            assertRejected(code, Map.of("builderId", "builder-1"));
        }

        private void assertRejected(ActionValidationCode code, Map<String, String> arguments) {
            MessageEnvelope<ActionRequest> request = request("BUILD_FARM", arguments);
            assertRejected(service.handle(connection, request), request, code);
        }

        private void assertRejected(
                CommandExecution<ActionDecision> result,
                MessageEnvelope<ActionRequest> request,
                ActionValidationCode code
        ) {
            assertFalse(result.result().accepted());
            assertFalse(result.stateChanged());
            assertEquals(0, result.revision());
            assertEquals(0, state.successfulActions);
            assertEquals(code.name(), lastError().code());
            assertEquals(request.messageId(), lastOutbound().message().correlation().orElseThrow());
        }

        private OutboundMessage lastOutbound() {
            return outbound.get(outbound.size() - 1);
        }

        private ErrorResponse lastError() {
            return (ErrorResponse) lastOutbound().message().payload();
        }
    }

    private static final class SecuredState {
        private OwnerId activePlayer;
        private final Map<String, OwnerId> owners = new HashMap<>();
        private final Map<String, Integer> actionPoints = new HashMap<>();
        private final Map<OwnerId, EnumMap<ResourceType, Integer>> resources = new HashMap<>();
        private boolean buildingAllowed = true;
        private int successfulActions;

        private SecuredState(OwnerId player) {
            activePlayer = player;
            owners.put("builder-1", player);
            actionPoints.put("builder-1", 1);
            EnumMap<ResourceType, Integer> treasury = new EnumMap<>(ResourceType.class);
            treasury.put(ResourceType.WOOD, 10);
            resources.put(player, treasury);
        }
    }
}
