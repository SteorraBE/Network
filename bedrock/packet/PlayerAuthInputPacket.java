package com.jaiden.steorra.core.network.bedrock.packet;

import com.jaiden.steorra.core.network.bedrock.BedrockBinary;
import com.jaiden.steorra.core.network.bedrock.BedrockProtocol;

import java.util.List;

public record PlayerAuthInputPacket(
        float pitch,
        float yaw,
        float positionX,
        float positionY,
        float positionZ,
        float motionX,
        float motionY,
        float headYaw,
        List<Integer> inputFlags,
        int inputMode,
        int playMode,
        int interactionModel,
        float interactRotationX,
        float interactRotationY,
        long inputTick,
        float deltaX,
        float deltaY,
        float deltaZ,
        List<BlockAction> blockActions,
        VehicleRotation vehicleRotation,
        Long predictedVehicle,
        float analogMoveX,
        float analogMoveY,
        float cameraOrientationX,
        float cameraOrientationY,
        float cameraOrientationZ,
        float rawMoveX,
        float rawMoveY,
        BedrockInventory.ItemUse itemUse,
        StackPackets.Request stackRequest
) implements BedrockPacket {
    public static final int FLAG_SNEAKING = 8;
    public static final int FLAG_SPRINTING = 20;
    public static final int FLAG_START_JUMPING = 31;
    public static final int FLAG_START_SWIMMING = 29;
    public static final int FLAG_STOP_SWIMMING = 30;
    public static final int FLAG_PERFORM_ITEM_INTERACTION = 34;
    public static final int FLAG_PERFORM_BLOCK_ACTIONS = 35;
    public static final int FLAG_PERFORM_ITEM_STACK_REQUEST = 36;
    public static final int FLAG_HANDLED_TELEPORT = 37;
    public static final int FLAG_START_FLYING = 42;
    public static final int FLAG_STOP_FLYING = 43;
    public static final int FLAG_IN_CLIENT_PREDICTED_IN_VEHICLE = 45;
    public static final int FLAG_VERTICAL_COLLISION = 50;

    public PlayerAuthInputPacket {
        inputFlags = List.copyOf(inputFlags);
        blockActions = List.copyOf(blockActions);
    }

    public PlayerAuthInputPacket(float pitch, float yaw, float positionX, float positionY, float positionZ,
                                 float motionX, float motionY, float headYaw, List<Integer> inputFlags,
                                 int inputMode, int playMode, int interactionModel, float interactRotationX,
                                 float interactRotationY, long inputTick, float deltaX, float deltaY, float deltaZ,
                                 List<BlockAction> blockActions, VehicleRotation vehicleRotation, Long predictedVehicle,
                                 float analogMoveX, float analogMoveY, float cameraOrientationX, float cameraOrientationY,
                                 float cameraOrientationZ, float rawMoveX, float rawMoveY) {
        this(pitch, yaw, positionX, positionY, positionZ, motionX, motionY, headYaw, inputFlags, inputMode,
                playMode, interactionModel, interactRotationX, interactRotationY, inputTick, deltaX, deltaY, deltaZ,
                blockActions, vehicleRotation, predictedVehicle, analogMoveX, analogMoveY, cameraOrientationX,
                cameraOrientationY, cameraOrientationZ, rawMoveX, rawMoveY, null, null);
    }

    public PlayerAuthInputPacket(float pitch, float yaw, float positionX, float positionY, float positionZ,
                                 float motionX, float motionY, float headYaw, List<Integer> inputFlags,
                                 int inputMode, int playMode, int interactionModel, float interactRotationX,
                                 float interactRotationY, long inputTick, float deltaX, float deltaY, float deltaZ,
                                 List<BlockAction> blockActions, VehicleRotation vehicleRotation, Long predictedVehicle,
                                 float analogMoveX, float analogMoveY, float cameraOrientationX, float cameraOrientationY,
                                 float cameraOrientationZ, float rawMoveX, float rawMoveY, BedrockInventory.ItemUse itemUse) {
        this(pitch, yaw, positionX, positionY, positionZ, motionX, motionY, headYaw, inputFlags, inputMode,
                playMode, interactionModel, interactRotationX, interactRotationY, inputTick, deltaX, deltaY, deltaZ,
                blockActions, vehicleRotation, predictedVehicle, analogMoveX, analogMoveY, cameraOrientationX,
                cameraOrientationY, cameraOrientationZ, rawMoveX, rawMoveY, itemUse, null);
    }

    @Override
    public int packetId() {
        return BedrockProtocol.PLAYER_AUTH_INPUT_PACKET;
    }

    public boolean hasInputFlag(int flag) {
        return inputFlags.contains(flag);
    }

    public boolean reportsOnGround() {
        return hasInputFlag(FLAG_VERTICAL_COLLISION) && deltaY <= 0
                && !hasInputFlag(FLAG_IN_CLIENT_PREDICTED_IN_VEHICLE);
    }

    public boolean hasFiniteMovement() {
        return Float.isFinite(pitch)
                && Float.isFinite(yaw)
                && Float.isFinite(positionX)
                && Float.isFinite(positionY)
                && Float.isFinite(positionZ)
                && Float.isFinite(motionX)
                && Float.isFinite(motionY)
                && Float.isFinite(headYaw)
                && Float.isFinite(interactRotationX)
                && Float.isFinite(interactRotationY)
                && Float.isFinite(deltaX)
                && Float.isFinite(deltaY)
                && Float.isFinite(deltaZ)
                && Float.isFinite(analogMoveX)
                && Float.isFinite(analogMoveY)
                && Float.isFinite(cameraOrientationX)
                && Float.isFinite(cameraOrientationY)
                && Float.isFinite(cameraOrientationZ)
                && Float.isFinite(rawMoveX)
                && Float.isFinite(rawMoveY)
                && (vehicleRotation == null || vehicleRotation.isFinite());
    }

    public record BlockAction(int action, BedrockBinary.BlockPosition blockPosition, int face) {}

    public record VehicleRotation(float x, float y) {
        public boolean isFinite() {
            return Float.isFinite(x) && Float.isFinite(y);
        }
    }
}
