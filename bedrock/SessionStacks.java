package com.jaiden.steorra.core.network.bedrock;

import com.jaiden.steorra.core.network.bedrock.packet.BedrockInventory;
import com.jaiden.steorra.core.network.bedrock.packet.StackPackets;
import com.jaiden.steorra.core.player.BuildingInventory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

final class SessionStacks {
    private final BedrockSession session;
    private final LinkedHashSet<Integer> recent = new LinkedHashSet<>();

    SessionStacks(BedrockSession session) { this.session = session; }

    void handle(List<StackPackets.Request> requests) {
        if (!session.buildingReady() || requests.isEmpty()) return;
        var results = new ArrayList<StackPackets.Result>(requests.size());
        boolean ok = true;
        for (var request : requests) {
            boolean fresh = recent.add(request.id());
            if (recent.size() > 512) recent.removeFirst();
            ok = ok && fresh && session.inventory.acceptTransaction() && apply(request);
            results.add(new StackPackets.Result(request.id(), ok));
        }
        session.sendPacket(new StackPackets.Responses(results), true);
        if (!ok) session.inventory.correctStackRequest();
    }

    private static int index(StackPackets.Slot slot) {
        if (slot.netId() != 0) return -1;
        int i = slot.index();
        return switch (slot.container()) {
            case 12, 29 -> i < BuildingInventory.SIZE ? i : -1;
            case 28 -> i < 9 ? i : -1;
            case 59 -> i == 0 ? BuildingInventory.SIZE : -1;
            default -> -1;
        };
    }

    private boolean apply(StackPackets.Request request) {
        if (request.id() >= 0 || request.actions().isEmpty() || !session.canUseInventory()
                || session.inventory.openContainer != null || session.movement.awaitingTeleport) return false;
        var actor = session.player;
        var before = actor.inventory();
        var drops = new ArrayList<BuildingInventory.Stack>();
        var slots = new ArrayList<>(before.contents().slots());
        slots.add(before.contents().cursor());
        for (var action : request.actions()) {
            int from = index(action.from());
            if (from < 0) return false;
            var source = slots.get(from);
            if (action.type() == 3) {
                if (session.storage == null || action.amount() <= 0 || source.count() < action.amount()) return false;
                drops.add(source.withCount(action.amount()));
                slots.set(from, source.withCount(source.count() - action.amount()));
                continue;
            }
            int to = index(action.to());
            if (to < 0 || from == to) return false;
            var dest = slots.get(to);
            if (action.type() == 2) {
                slots.set(from, dest);
                slots.set(to, source);
            } else {
                int amount = action.amount();
                if (amount <= 0 || amount > source.count() || dest.count() + amount > source.maxStackSize()
                        || dest.count() != 0 && !source.sameKind(dest)) return false;
                slots.set(from, source.withCount(source.count() - amount));
                slots.set(to, source.withCount(dest.count() + amount));
            }
        }
        var changes = new ArrayList<BedrockInventory.Action>();
        for (int i = 0; i < slots.size(); i++) {
            boolean cursor = i == BuildingInventory.SIZE;
            var previous = cursor ? before.contents().cursor() : before.contents().slots().get(i);
            if (previous.equals(slots.get(i))) continue;
            changes.add(new BedrockInventory.Action(BedrockInventory.Action.CONTAINER,
                    cursor ? BedrockInventory.UI_WINDOW : BedrockInventory.PLAYER_INVENTORY,
                    cursor ? BedrockInventory.CURSOR_SLOT : i, item(previous), item(slots.get(i))));
        }
        if (changes.isEmpty()) return false;
        for (var drop : drops) changes.add(new BedrockInventory.Action(BedrockInventory.Action.WORLD, null, 0,
                BedrockInventory.ItemStack.EMPTY, item(drop)));
        return actor.inventory().equals(before) && session.inventory.handleInventoryChanges(
                new BedrockInventory.Transaction(null, true, changes));
    }

    private BedrockInventory.ItemStack item(BuildingInventory.Stack stack) {
        return BedrockBuilding.stack(session.currentWorld, stack, session.blockRuntimeIds);
    }
}
