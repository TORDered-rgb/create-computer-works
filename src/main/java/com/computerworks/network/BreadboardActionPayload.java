package com.computerworks.network;

import com.computerworks.ComputerWorks;
import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.breadboard.CrossJumper;
import com.computerworks.breadboard.PlacedPart;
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

/** Server-side breadboard edits. A carried compiled chip or switch is placed from the cursor. */
public record BreadboardActionPayload(BlockPos pos, int board, int action, int a, int b, int c) implements CustomPacketPayload {
    public static final int PLACE_CHIP = 1;
    public static final int PICKUP_CHIP = 2;
    public static final int REMOVE_HOLE = 3;
    public static final int ADD_JUMPER = 4;
    public static final int UNDO = 5;
    public static final int REDO = 6;
    public static final int ADD_CROSS = 7;
    public static final int TOGGLE = 8;

    public static final Type<BreadboardActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "breadboard_action")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, BreadboardActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos);
                buf.writeVarInt(payload.board);
                buf.writeVarInt(payload.action);
                buf.writeVarInt(payload.a);
                buf.writeVarInt(payload.b);
                buf.writeVarInt(payload.c);
            },
            buf -> new BreadboardActionPayload(
                    buf.readBlockPos(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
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
        if (board == null || board.board(payload.board) == null) {
            return;
        }
        switch (payload.action) {
            case PLACE_CHIP -> placeChip(player, menu, board, payload.board, payload.a);
            case PICKUP_CHIP -> pickupChip(menu, board, payload.board, payload.a);
            case REMOVE_HOLE -> removeHole(player, board, payload.board, payload.a);
            case ADD_JUMPER -> addJumper(player, board, payload.board, payload.a, payload.b, payload.c);
            case UNDO -> board.undo(payload.board);
            case REDO -> board.redo(payload.board);
            case ADD_CROSS -> addCross(player, board, payload.board, payload.a, payload.b, payload.c);
            case TOGGLE -> toggle(board, payload.board, payload.a);
            default -> {
            }
        }
        board.markUpdated();
        menu.broadcastChanges();
    }

    private static void placeChip(ServerPlayer player, BreadboardMenu menu, BreadboardBlockEntity board, int index, int anchorCol) {
        ItemStack carried = menu.getCarried();
        BreadboardState state = board.state(index);
        if (PlacedPart.kindOf(carried) != null) {
            int hole = carried.is(com.computerworks.registry.ModItems.SLIDE_SWITCH.get())
                    ? anchorCol
                    : com.computerworks.breadboard.BreadboardSpec.terminalHole(anchorCol, com.computerworks.breadboard.BreadboardSpec.ROW_E);
            if (PlacedPart.kindOf(carried) == PlacedPart.Kind.SLIDE) {
                hole = anchorCol;
            }
            board.pushUndo(index);
            if (!state.placePart(hole, carried)) {
                tell(player, "message.computerworks.breadboard_no_fit");
                return;
            }
            carried.shrink(1);
            menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            return;
        }
        String failure = state.placeFailure(anchorCol, carried);
        if (failure != null) {
            tell(player, failure);
            return;
        }
        ItemStack moving = carried.copy();
        moving.setCount(1);
        board.pushUndo(index);
        if (!state.placeChip(anchorCol, moving)) {
            tell(player, "message.computerworks.breadboard_no_fit");
            return;
        }
        carried.shrink(1);
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
    }

    private static void pickupChip(BreadboardMenu menu, BreadboardBlockEntity board, int index, int hole) {
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        BreadboardState state = board.state(index);
        if (state.chipAt(hole) == null && state.partAt(hole) == null) {
            return;
        }
        board.pushUndo(index);
        ItemStack taken = state.chipAt(hole) != null ? state.removeChipAt(hole) : state.removePartAt(hole);
        menu.setCarried(taken);
    }

    private static void removeHole(ServerPlayer player, BreadboardBlockEntity board, int index, int hole) {
        BreadboardState state = board.state(index);
        if (state.chipAt(hole) != null || state.partAt(hole) != null) {
            board.pushUndo(index);
            ItemStack stack = state.chipAt(hole) != null ? state.removeChipAt(hole) : state.removePartAt(hole);
            if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                player.drop(stack, false);
            }
            return;
        }
        if (board.removeLinkAt(index, hole)) {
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
        board.pushUndo(index);
        state.removeJumperAt(hole);
    }

    private static void addJumper(ServerPlayer player, BreadboardBlockEntity board, int index, int from, int to, int color) {
        BreadboardState snapshot = board.state(index).copy();
        if (!board.state(index).addJumper(from, to, color)) {
            tell(player, "message.computerworks.breadboard_jumper");
            return;
        }
        board.pushUndoFrom(index, snapshot);
    }

    private static void addCross(ServerPlayer player, BreadboardBlockEntity board, int fromBoard, int fromHole, int toHole, int packed) {
        int toBoard = packed & 0xFF;
        int color = packed >> 8;
        try {
            if (!board.addLink(new CrossJumper(fromBoard, fromHole, toBoard, toHole, color))) {
                tell(player, "message.computerworks.breadboard_jumper");
            }
        } catch (IllegalArgumentException exception) {
            tell(player, "message.computerworks.breadboard_jumper");
        }
    }

    private static void toggle(BreadboardBlockEntity board, int index, int hole) {
        board.pushUndo(index);
        if (!board.state(index).togglePartAt(hole)) {
            board.undo(index);
        }
    }

    private static void tell(ServerPlayer player, String key) {
        PacketDistributor.sendToPlayer(player, new BreadboardStatusPayload(key));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
