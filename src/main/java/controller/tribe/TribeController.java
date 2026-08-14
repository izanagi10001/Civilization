package controller.tribe;

import model.entity.EntityId;
import model.game.GameState;
import model.notification.GameNotification;
import model.notification.NotificationType;
import model.resources.ResourceType;
import model.resources.Treasury;
import model.tribe.Tribe;
import model.tribe.TribeType;
import model.tribe.mission.MissionStatus;
import model.tribe.mission.TribeMission;
import model.tribe.mission.TribeMissionEvaluator;
import model.tribe.relation.TribeRelationStatus;

import java.util.Map;
import java.util.Objects;

public final class TribeController {
    private static final Map<ResourceType, Integer> GIFT_RELATION_PER_TEN = Map.of(
            ResourceType.FOOD, 2,
            ResourceType.WOOD, 2,
            ResourceType.STONE, 3,
            ResourceType.IRON, 3
    );
    private static final Map<ResourceType, Integer> PEACE_COST = Map.of(
            ResourceType.FOOD, 30,
            ResourceType.WOOD, 30,
            ResourceType.IRON, 30
    );

    private final GameState state;
    private final TribeMissionEvaluator missionEvaluator;
    private final TribeMissionRewardService rewardService;

    public TribeController(GameState state) {
        this.state = Objects.requireNonNull(state, "state");
        this.missionEvaluator = new TribeMissionEvaluator();
        this.rewardService = new TribeMissionRewardService();
    }

    public int refreshDiscoveries() {
        int discoveredCount = 0;
        for (Tribe tribe : state.getTribes()) {
            if (tribe.isDiscovered() || tribe.isDefeated() || !tribe.getCampHex().isDiscovered()) continue;
            tribe.discover();
            discoveredCount++;
            state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                    NotificationType.TRIBE_DISCOVERED, "Discovered " + tribe.getName() + "."));
        }
        return discoveredCount;
    }

    public TribeInteractionResult sendGift(EntityId tribeId, ResourceType resourceType, int amount) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null) return TribeInteractionResult.rejected("The tribe is unavailable.");
        if (!tribe.getRelationState().allowsGift()) {
            return TribeInteractionResult.rejected("A tribe at war does not accept gifts.");
        }
        Integer relationPerTen = GIFT_RELATION_PER_TEN.get(resourceType);
        if (relationPerTen == null || amount <= 0 || amount % 10 != 0) {
            return TribeInteractionResult.rejected("Gift amounts must be positive multiples of 10.");
        }
        Treasury treasury = state.getPlayerTownHall().getTreasury();
        if (!treasury.consumeResource(resourceType, amount)) {
            return TribeInteractionResult.rejected("The treasury does not contain enough resources.");
        }
        TribeRelationStatus previous = tribe.getRelationStatus();
        tribe.changeRelation(amount / 10 * relationPerTen);
        publishRelationChange(tribe, previous);
        return TribeInteractionResult.success("Gift delivered. Relation is now " + tribe.getRelationScore() + ".");
    }

    public TribeInteractionResult acceptMission(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null) return TribeInteractionResult.rejected("The tribe is unavailable.");
        TribeMission mission = tribe.getMission().orElse(null);
        if (!tribe.getRelationState().allowsMission() || tribe.getRelationScore() < 20) {
            return TribeInteractionResult.rejected("A relation of at least 20 is required.");
        }
        if (mission == null || !mission.accept(state.getCurrentTurn())) {
            return TribeInteractionResult.rejected("No mission is available to accept.");
        }
        return TribeInteractionResult.success("Mission accepted. Deadline: Turn " + mission.getDeadlineTurn() + ".");
    }

    public TribeInteractionResult fulfillMissionObjective(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null) return TribeInteractionResult.rejected("The tribe is unavailable.");
        TribeMission mission = tribe.getMission().orElse(null);
        if (mission == null || mission.getStatus() != MissionStatus.ACTIVE) {
            return TribeInteractionResult.rejected("There is no active mission objective to fulfill.");
        }
        if (!mission.getType().getDeliveryCost().isEmpty()) {
            if (!state.getPlayerTownHall().getTreasury().spend(mission.getType().getDeliveryCost())) {
                return TribeInteractionResult.rejected("The required delivery resources are missing.");
            }
            mission.markReady();
        } else if (!missionEvaluator.evaluateAutomaticObjective(state, tribe, mission)) {
            return TribeInteractionResult.rejected("The mission condition has not been completed yet.");
        }
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.MISSION_READY, tribe.getName() + " mission is ready to turn in."));
        return TribeInteractionResult.success("Mission objective completed.");
    }

    public TribeInteractionResult turnInMission(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null) return TribeInteractionResult.rejected("The tribe is unavailable.");
        TribeMission mission = tribe.getMission().orElse(null);
        if (mission == null || mission.getStatus() != MissionStatus.READY_TO_TURN_IN) {
            return TribeInteractionResult.rejected("The mission is not ready to turn in.");
        }
        TribeRelationStatus previous = tribe.getRelationStatus();
        TribeInteractionResult rewardResult = rewardService.apply(state, tribe, mission);
        if (!rewardResult.successful()) return rewardResult;
        mission.turnIn();
        publishRelationChange(tribe, previous);
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.MISSION_COMPLETED, tribe.getName() + " mission was completed."));
        return rewardResult;
    }

    public TribeInteractionResult cancelMission(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null || !tribe.cancelMission()) {
            return TribeInteractionResult.rejected("There is no mission that can be cancelled.");
        }
        TribeRelationStatus previous = tribe.getRelationStatus();
        tribe.changeRelation(-5);
        tribe.blockMissionsUntil(state.getCurrentTurn() + 5);
        publishRelationChange(tribe, previous);
        return TribeInteractionResult.success("Mission cancelled. Relation decreased by 5.");
    }

    public TribeInteractionResult declareWar(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null) return TribeInteractionResult.rejected("The tribe is unavailable.");
        if (!tribe.getRelationState().allowsWarDeclaration()) {
            return TribeInteractionResult.rejected("The player is already at war with this tribe.");
        }
        applyWarHappinessPenalty(tribe.getRelationStatus());
        tribe.declareWar();
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.WAR_DECLARED, "War declared on " + tribe.getName() + "."));
        return TribeInteractionResult.success("War declared.");
    }

    private void applyWarHappinessPenalty(TribeRelationStatus relationStatus) {
        if (relationStatus == TribeRelationStatus.ALLIED) state.getHappiness().adjustInstantly(-15);
        else if (relationStatus == TribeRelationStatus.FRIENDLY) state.getHappiness().adjustInstantly(-5);
    }

    public TribeInteractionResult requestPeace(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null || !tribe.getRelationState().allowsPeaceRequest()) {
            return TribeInteractionResult.rejected("Peace can only be requested from an enemy tribe.");
        }
        if (!state.getPlayerTownHall().getTreasury().spend(PEACE_COST)) {
            return TribeInteractionResult.rejected("Peace requires 30 Food, 30 Wood, and 30 Iron.");
        }
        tribe.establishPeace();
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.PEACE_ESTABLISHED, "Peace established with " + tribe.getName() + "."));
        return TribeInteractionResult.success("Peace established. Relation is now -10.");
    }

    public TribeInteractionResult requestAlliance(EntityId tribeId) {
        Tribe tribe = availableTribe(tribeId);
        if (tribe == null) return TribeInteractionResult.rejected("The tribe is unavailable.");
        if (!tribe.getRelationState().allowsAllianceRequest() || tribe.getRelationScore() < 70) {
            return TribeInteractionResult.rejected("A relation of at least 70 and no active war are required.");
        }
        String incompatibility = allianceIncompatibility(tribe);
        if (incompatibility != null) return TribeInteractionResult.rejected(incompatibility);
        if (!tribe.formAlliance()) return TribeInteractionResult.rejected("The alliance could not be formed.");
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.ALLIANCE_FORMED, "Alliance formed with " + tribe.getName() + "."));
        return TribeInteractionResult.success("Alliance formed. " + tribe.getType().getAllianceBenefit());
    }

    private Tribe availableTribe(EntityId tribeId) {
        return state.findTribe(tribeId)
                .filter(Tribe::isDiscovered)
                .filter(tribe -> !tribe.isDefeated())
                .orElse(null);
    }

    private String allianceIncompatibility(Tribe candidate) {
        for (Tribe allied : state.getTribes().stream()
                .filter(tribe -> tribe.getRelationStatus() == TribeRelationStatus.ALLIED)
                .toList()) {
            if (candidate.getType() == TribeType.WARRIOR || allied.getType() == TribeType.WARRIOR) {
                return "The Warrior Tribe cannot share an alliance with another tribe.";
            }
            if (candidate.getType() == TribeType.FARMER && allied.getType() == TribeType.MOUNTAIN
                    || candidate.getType() == TribeType.MOUNTAIN && allied.getType() == TribeType.FARMER) {
                return "Farmer and Mountain tribes cannot be allied at the same time.";
            }
        }
        return null;
    }

    private void publishRelationChange(Tribe tribe, TribeRelationStatus previous) {
        if (previous == tribe.getRelationStatus()) return;
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.RELATION_CHANGED, tribe.getName() + " is now "
                + tribe.getRelationStatus().getDisplayName() + "."));
    }
}
