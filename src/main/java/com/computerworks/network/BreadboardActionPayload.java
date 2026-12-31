package com.computerworks.network;

import com.computerworks.ComputerWorks;
import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.menu.BreadboardMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-side breadboard edits. Chips move between the player inventory and the board with no dupes. */
public record BreadboardActionPayload(BlockPos pos, int action, int a, int b, int c) implements CustomPacketPayload {
    public static final int PLACE_CHIP = 1;
    public static final int REMOVE_HOLE = 2;
    public static final int ADD_JUMPER = 3;
    public static final int UNDO = 4;
    public static final int REDO = 5;

    public static final Type<BreadboardActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "breadboard_action")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, BreadboardActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos);
                buf.writeVarInt(payload.action);
                buf.writeVarInt(payload.a);
                buf.writeVarInt(payload.b);
                buf.writeVarInt(payload.c);
            },
            buf -> new BreadboardActionPayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt())
    );

    public static void handle(BreadboardActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> apply(context, payload));
    }

    private static void apply(IPayloadContext context, BreadboardActionPayload payload) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.containerMenu instanceof BreadboardMenu menu) || !menu.stillValid(player) || !menu.getBlockPos().equals(payload.pos)) {
            return;
        }
        BreadboardBlockEntity board = menu.board(player);
        if (board == null) {
            return;
        }
        switch (payload.action) {
            case PLACE_CHIP -> placeChip(player, board, payload.a, payload.b);
            case REMOVE_HOLE -> removeHole(player, board, payload.a);
            case ADD_JUMPER -> addJumper(player, board, payload.a, payload.b, payload.c);
            case UNDO -> board.undo();
            case REDO -> board.redo();
            default -> {
            }
        }
    }

    private static void placeChip(ServerPlayer player, BreadboardBlockEntity board, int inventoryIndex, int anchorCol) {
        if (inventoryIndex < 0 || inventoryIndex >= 36) {
            return;
        }
        ItemStack chosen = player.getInventory().getItem(inventoryIndex);
        String failure = board.state().placeFailure(anchorCol, chosen);
        if (failure != null) {
            tell(player, failure);
            return;
        }
        ItemStack moving = chosen.copy();
        moving.setCount(1);
        chosen.shrink(1);
        if (chosen.isEmpty()) {
            player.getInventory().setItem(inventoryIndex, ItemStack.EMPTY);
        }
        board.pushUndo();
        if (!board.state().placeChip(anchorCol, moving)) {
            giveOrDrop(player, moving);
            tell(player, "message.computerworks.breadboard_no_fit");
            board.markUpdated();
            return;
        }
        player.getInventory().setChanged();
        board.markUpdated();
    }

    private static void removeHole(ServerPlayer player, BreadboardBlockEntity board, int hole) {
        BreadboardState state = board.state();
        if (state.chipAt(hole) != null) {
            board.pushUndo();
            giveOrDrop(player, state.removeChipAt(hole));
            board.markUpdated();
            return;
        }
        boolean hasJumper = false;
        for (BreadboardJumper jumper : state.jumpers()) {
            if (jumper.touches(hole)) {
                hasJumper = true;
                break;
            }
        }
        if (!hasJumper) {
            return;
        }
        board.pushUndo();
        state.removeJumperAt(hole);
        board.markUpdated();
    }

    private static void addJumper(ServerPlayer player, BreadboardBlockEntity board, int from, int to, int color) {
        BreadboardState snapshot = board.state().copy();
        if (!board.state().addJumper(from, to, color)) {
            tell(player, "message.computerworks.breadboard_jumper");
            return;
        }
        board.pushUndoFrom(snapshot);
        board.markUpdated();
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            player.drop(stack, false);
        }
        player.getInventory().setChanged();
    }

    private static void tell(ServerPlayer player, String key) {
        PacketDistributor.sendToPlayer(player, new BreadboardStatusPayload(key));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
