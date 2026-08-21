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
import java.util.stream.Collectors;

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

    public TribeActionAvailability getGiftAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        Tribe tribe = availableTribe(tribeId);
        if (!tribe.getRelationState().allowsGift()) {
            return TribeActionAvailability.unavailable("Enemy tribes do not accept gifts.");
        }
        return TribeActionAvailability.available("Send Food, Wood, Stone, or Iron in multiples of 10.");
    }

    public TribeActionAvailability getMissionAcceptAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        Tribe tribe = availableTribe(tribeId);
        TribeMission mission = tribe.getMission().orElse(null);
        if (!tribe.getRelationState().allowsMission() || tribe.getRelationScore() < 20) {
            return TribeActionAvailability.unavailable("A relation score of at least 20 is required.");
        }
        if (mission == null || mission.getStatus() != MissionStatus.AVAILABLE) {
            return TribeActionAvailability.unavailable("No available mission can be accepted.");
        }
        return TribeActionAvailability.available("Accept before Turn "
                + (state.getCurrentTurn() + mission.getType().getDurationTurns()) + ".");
    }

    public TribeActionAvailability getMissionObjectiveAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        Tribe tribe = availableTribe(tribeId);
        TribeMission mission = tribe.getMission().orElse(null);
        if (mission == null || mission.getStatus() != MissionStatus.ACTIVE) {
            return TribeActionAvailability.unavailable("There is no active mission objective to submit.");
        }
        if (!mission.getType().getDeliveryCost().isEmpty()) {
            if (!state.getPlayerTownHall().getTreasury().canAfford(mission.getType().getDeliveryCost())) {
                return TribeActionAvailability.unavailable("Missing delivery resources: "
                        + formatResources(mission.getType().getDeliveryCost()) + ".");
            }
            return TribeActionAvailability.available("Deliver "
                    + formatResources(mission.getType().getDeliveryCost()) + ".");
        }
        if (!missionEvaluator.isAutomaticObjectiveSatisfied(state, tribe, mission)) {
            return TribeActionAvailability.unavailable("Objective incomplete: "
                    + mission.getType().getDescription());
        }
        return TribeActionAvailability.available("The objective is complete and ready to submit.");
    }

    public TribeActionAvailability getMissionTurnInAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        TribeMission mission = availableTribe(tribeId).getMission().orElse(null);
        if (mission == null || mission.getStatus() != MissionStatus.READY_TO_TURN_IN) {
            return TribeActionAvailability.unavailable("Complete the mission objective first.");
        }
        return TribeActionAvailability.available("Claim the mission reward.");
    }

    public TribeActionAvailability getMissionCancellationAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        TribeMission mission = availableTribe(tribeId).getMission().orElse(null);
        if (mission == null || !mission.isOpen() || mission.getStatus() == MissionStatus.AVAILABLE) {
            return TribeActionAvailability.unavailable("There is no accepted mission to cancel.");
        }
        return TribeActionAvailability.available("Cancel with a relation penalty of 5.");
    }

    public TribeActionAvailability getWarDeclarationAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        if (!availableTribe(tribeId).getRelationState().allowsWarDeclaration()) {
            return TribeActionAvailability.unavailable("The player is already at war with this tribe.");
        }
        return TribeActionAvailability.available("Starts war, sets relation to -100, and cancels its mission.");
    }

    public TribeActionAvailability getPeaceAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        if (!availableTribe(tribeId).getRelationState().allowsPeaceRequest()) {
            return TribeActionAvailability.unavailable("Peace can only be requested during war.");
        }
        if (!state.getPlayerTownHall().getTreasury().canAfford(PEACE_COST)) {
            return TribeActionAvailability.unavailable("Peace requires " + formatResources(PEACE_COST) + ".");
        }
        return TribeActionAvailability.available("Pay " + formatResources(PEACE_COST)
                + " and reset relation to -10.");
    }

    public TribeActionAvailability getAllianceAvailability(EntityId tribeId) {
        TribeActionAvailability access = getTribeAccessAvailability(tribeId);
        if (!access.available()) return access;
        Tribe tribe = availableTribe(tribeId);
        if (tribe.getRelationStatus() == TribeRelationStatus.ALLIED) {
            return TribeActionAvailability.unavailable("This tribe is already allied with the player.");
        }
        if (!tribe.getRelationState().allowsAllianceRequest() || tribe.getRelationScore() < 70) {
            return TribeActionAvailability.unavailable(
                    "Alliance requires a Friendly relation score of at least 70.");
        }
        String incompatibility = allianceIncompatibility(tribe);
        if (incompatibility != null) return TribeActionAvailability.unavailable(incompatibility);
        return TribeActionAvailability.available("Form an alliance: " + tribe.getType().getAllianceBenefit());
    }

    public TribeInteractionResult sendGift(EntityId tribeId, ResourceType resourceType, int amount) {
        TribeActionAvailability availability = getGiftAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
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
        TribeActionAvailability availability = getMissionAcceptAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
        TribeMission mission = tribe.getMission().orElse(null);
        if (!mission.accept(state.getCurrentTurn())) return TribeInteractionResult.rejected("Mission acceptance failed.");
        return TribeInteractionResult.success("Mission accepted. Deadline: Turn " + mission.getDeadlineTurn() + ".");
    }

    public TribeInteractionResult fulfillMissionObjective(EntityId tribeId) {
        TribeActionAvailability availability = getMissionObjectiveAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
        TribeMission mission = tribe.getMission().orElse(null);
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
        TribeActionAvailability availability = getMissionTurnInAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
        TribeMission mission = tribe.getMission().orElse(null);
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
        TribeActionAvailability availability = getMissionCancellationAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
        if (!tribe.cancelMission()) return TribeInteractionResult.rejected("Mission cancellation failed.");
        TribeRelationStatus previous = tribe.getRelationStatus();
        tribe.changeRelation(-5);
        tribe.blockMissionsUntil(state.getCurrentTurn() + 5);
        publishRelationChange(tribe, previous);
        return TribeInteractionResult.success("Mission cancelled. Relation decreased by 5.");
    }

    public TribeInteractionResult declareWar(EntityId tribeId) {
        TribeActionAvailability availability = getWarDeclarationAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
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
        TribeActionAvailability availability = getPeaceAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
        if (!state.getPlayerTownHall().getTreasury().spend(PEACE_COST)) {
            return TribeInteractionResult.rejected("Peace requires 30 Food, 30 Wood, and 30 Iron.");
        }
        tribe.establishPeace();
        state.getNotificationCenter().publish(new GameNotification(state.getCurrentTurn(),
                NotificationType.PEACE_ESTABLISHED, "Peace established with " + tribe.getName() + "."));
        return TribeInteractionResult.success("Peace established. Relation is now -10.");
    }

    public TribeInteractionResult requestAlliance(EntityId tribeId) {
        TribeActionAvailability availability = getAllianceAvailability(tribeId);
        if (!availability.available()) return TribeInteractionResult.rejected(availability.message());
        Tribe tribe = availableTribe(tribeId);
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

    private TribeActionAvailability getTribeAccessAvailability(EntityId tribeId) {
        Tribe tribe = state.findTribe(tribeId).orElse(null);
        if (tribe == null) return TribeActionAvailability.unavailable("The selected tribe does not exist.");
        if (!tribe.isDiscovered()) return TribeActionAvailability.unavailable("This tribe has not been discovered.");
        if (tribe.isDefeated()) return TribeActionAvailability.unavailable("This tribe has been defeated.");
        return TribeActionAvailability.available("The tribe is available.");
    }

    private String formatResources(Map<ResourceType, Integer> resources) {
        return resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey((first, second) -> Integer.compare(
                        resourceOrder(first), resourceOrder(second))))
                .map(entry -> entry.getValue() + " " + displayName(entry.getKey()))
                .collect(Collectors.joining(", "));
    }

    private int resourceOrder(ResourceType resourceType) {
        return switch (resourceType) {
            case FOOD -> 0;
            case WOOD -> 1;
            case STONE -> 2;
            case IRON -> 3;
            case ANIMAL -> 4;
            case NONE -> 5;
        };
    }

    private String displayName(ResourceType resourceType) {
        String value = resourceType.name().toLowerCase();
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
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
