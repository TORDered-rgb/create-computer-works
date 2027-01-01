package com.computerworks.blockentity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.computerworks.block.BreadboardBlock;
import com.computerworks.breadboard.BreadboardMount;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.breadboard.CrossJumper;
import com.computerworks.component.BreadboardContents;
import com.computerworks.menu.BreadboardMenu;
import com.computerworks.registry.ModBlockEntities;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BreadboardBlockEntity extends BlockEntity implements MenuProvider {
    private final List<MountedBoard> boards = new ArrayList<>();
    private final List<CrossJumper> links = new ArrayList<>();
    private int openBoard;
    private boolean dropped;
    private int simTicks;

    public BreadboardBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BREADBOARD.get(), pos, blockState);
    }

    public List<MountedBoard> boards() {
        return List.copyOf(boards);
    }

    public int boardCount() {
        return boards.size();
    }

    public MountedBoard board(int index) {
        if (index < 0 || index >= boards.size()) {
            return null;
        }
        return boards.get(index);
    }

    public BreadboardState state() {
        return state(0);
    }

    public BreadboardState state(int index) {
        MountedBoard board = board(index);
        return board == null ? new BreadboardState() : board.state;
    }

    public List<CrossJumper> links() {
        return List.copyOf(links);
    }

    public int offsetU() {
        return boards.isEmpty() ? 0 : boards.get(0).offsetU;
    }

    public int offsetV() {
        return boards.isEmpty() ? 0 : boards.get(0).offsetV;
    }

    public void setOpenBoard(int index) {
        this.openBoard = index;
    }

    public int openBoard() {
        return openBoard;
    }

    /** Place the first board after the block item lands. */
    public void setMount(int offsetU, int offsetV) {
        BlockState state = getBlockState();
        if (boards.isEmpty()) {
            addBoard(state.getValue(BreadboardBlock.ATTACH), state.getValue(BreadboardBlock.FACING), offsetU, offsetV, null);
        } else {
            boards.get(0).offsetU = offsetU;
            boards.get(0).offsetV = offsetV;
            markUpdated();
        }
    }

    public boolean addBoard(Direction attach, Direction facing, int offsetU, int offsetV, BreadboardContents contents) {
        if (!BreadboardMount.fits(offsetU, offsetV, BreadboardMount.alongU(attach, facing))) {
            return false;
        }
        BreadboardMount.Box box = BreadboardMount.box(attach, facing, offsetU, offsetV);
        for (MountedBoard board : boards) {
            if (board.box().overlaps(box)) {
                return false;
            }
        }
        MountedBoard board = new MountedBoard(attach, facing, offsetU, offsetV);
        if (contents != null) {
            board.state.loadContents(contents);
        }
        boards.add(board);
        markUpdated();
        return true;
    }

    public void restore(BreadboardContents contents) {
        if (boards.isEmpty()) {
            BlockState state = getBlockState();
            addBoard(state.getValue(BreadboardBlock.ATTACH), state.getValue(BreadboardBlock.FACING), 2, 6, contents);
            return;
        }
        boards.get(0).state.loadContents(contents);
        markUpdated();
    }

    public int boardAt(double localX, double localY, double localZ) {
        double x = localX * 16.0;
        double y = localY * 16.0;
        double z = localZ * 16.0;
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < boards.size(); i++) {
            BreadboardMount.Box box = boards.get(i).box();
            if (box.contains(x, y, z)) {
                return i;
            }
            double dist = box.distanceSq(x, y, z);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return bestDist <= 2.25 ? best : -1;
    }

    public boolean adjacent(int a, int b) {
        MountedBoard left = board(a);
        MountedBoard right = board(b);
        return left != null && right != null && left.box().adjacent(right.box());
    }

    public boolean addLink(CrossJumper link) {
        if (board(link.boardA()) == null || board(link.boardB()) == null || !adjacent(link.boardA(), link.boardB())) {
            return false;
        }
        for (CrossJumper existing : links) {
            if (existing.touches(link.boardA(), link.holeA()) && existing.touches(link.boardB(), link.holeB())) {
                return false;
            }
        }
        links.add(link);
        markUpdated();
        return true;
    }

    public boolean removeLinkAt(int board, int hole) {
        boolean removed = links.removeIf(link -> link.touches(board, hole));
        if (removed) {
            markUpdated();
        }
        return removed;
    }

    public void pushUndo(int index) {
        MountedBoard board = board(index);
        if (board != null) {
            board.pushUndo(board.state.copy());
        }
    }

    public void pushUndoFrom(int index, BreadboardState snapshot) {
        MountedBoard board = board(index);
        if (board != null) {
            board.pushUndo(snapshot);
        }
    }

    public boolean undo(int index) {
        MountedBoard board = board(index);
        return board != null && board.undo(level == null ? null : level.registryAccess());
    }

    public boolean redo(int index) {
        MountedBoard board = board(index);
        return board != null && board.redo(level == null ? null : level.registryAccess());
    }

    public void markUpdated() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void dropAsItem() {
        if (dropped || level == null || level.isClientSide) {
            return;
        }
        dropped = true;
        for (int i = 0; i < boards.size(); i++) {
            dropBoard(i, false);
        }
        boards.clear();
        links.clear();
    }

    /** Remove one board and drop it with its components. Returns true when the block should stay. */
    public boolean removeBoard(int index) {
        if (index < 0 || index >= boards.size() || level == null || level.isClientSide) {
            return boards.size() > 1;
        }
        dropBoard(index, true);
        boards.remove(index);
        int removed = index;
        links.removeIf(link -> link.boardA() == removed || link.boardB() == removed);
        for (int i = 0; i < links.size(); i++) {
            CrossJumper link = links.get(i);
            int a = link.boardA() > removed ? link.boardA() - 1 : link.boardA();
            int b = link.boardB() > removed ? link.boardB() - 1 : link.boardB();
            links.set(i, new CrossJumper(a, link.holeA(), b, link.holeB(), link.color()));
        }
        if (boards.isEmpty()) {
            return false;
        }
        markUpdated();
        return true;
    }

    private void dropBoard(int index, boolean single) {
        MountedBoard board = boards.get(index);
        ItemStack stack = new ItemStack(ModItems.BREADBOARD.get());
        BreadboardContents contents = BreadboardContents.from(board.state);
        if (!contents.isEmpty()) {
            stack.set(ModDataComponents.BREADBOARD_CONTENTS.get(), contents);
        }
        board.state.takeAllChips();
        Block.popResource(level, worldPosition, stack);
        if (single) {
            markUpdated();
        }
    }

    public void dropUnsupported(Direction brokenFace) {
        for (int i = boards.size() - 1; i >= 0; i--) {
            if (boards.get(i).attach == brokenFace) {
                if (!removeBoard(i) && level != null) {
                    level.removeBlock(worldPosition, false);
                    return;
                }
            }
        }
    }

    public VoxelShape shape(BlockState state) {
        if (boards.isEmpty()) {
            return defaultShape(state);
        }
        VoxelShape shape = Shapes.empty();
        for (MountedBoard board : boards) {
            BreadboardMount.Box box = board.box();
            shape = Shapes.or(shape, Block.box(box.x0(), box.y0(), box.z0(), box.x1(), box.y1(), box.z1()));
        }
        return shape;
    }

    public static VoxelShape defaultShape(BlockState state) {
        Direction attach = state.getValue(BreadboardBlock.ATTACH);
        Direction facing = state.getValue(BreadboardBlock.FACING);
        boolean along = BreadboardMount.alongU(attach, facing);
        BreadboardMount.Offset offset = BreadboardMount.snap(8, 8, along);
        BreadboardMount.Box box = BreadboardMount.box(attach, facing, offset.u(), offset.v());
        return Block.box(box.x0(), box.y0(), box.z0(), box.x1(), box.y1(), box.z1());
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, BreadboardBlockEntity board) {
        board.simTicks++;
        // Four sub-steps per game tick, shared by every board linked in this block.
        com.computerworks.breadboard.BreadboardSimulator.step(board);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (MountedBoard board : boards) {
            CompoundTag boardTag = new CompoundTag();
            boardTag.putString("Attach", board.attach.getName());
            boardTag.putString("Facing", board.facing.getName());
            boardTag.putInt("OffU", board.offsetU);
            boardTag.putInt("OffV", board.offsetV);
            boardTag.put("Board", board.state.save(registries));
            list.add(boardTag);
        }
        tag.put("Boards", list);
        ListTag linkTags = new ListTag();
        for (CrossJumper link : links) {
            CompoundTag linkTag = new CompoundTag();
            linkTag.putInt("A", link.boardA());
            linkTag.putInt("HA", link.holeA());
            linkTag.putInt("B", link.boardB());
            linkTag.putInt("HB", link.holeB());
            linkTag.putInt("Color", link.color());
            linkTags.add(linkTag);
        }
        tag.put("Links", linkTags);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boards.clear();
        links.clear();
        if (tag.contains("Boards")) {
            ListTag list = tag.getList("Boards", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag boardTag = list.getCompound(i);
                Direction attach = Direction.byName(boardTag.getString("Attach"));
                Direction facing = Direction.byName(boardTag.getString("Facing"));
                if (attach == null) {
                    attach = Direction.UP;
                }
                if (facing == null || facing.getAxis() == Direction.Axis.Y) {
                    facing = Direction.NORTH;
                }
                MountedBoard board = new MountedBoard(attach, facing, boardTag.getInt("OffU"), boardTag.getInt("OffV"));
                board.state.load(boardTag.getCompound("Board"), registries);
                boards.add(board);
            }
        } else if (tag.contains("Board")) {
            BlockState state = getBlockState();
            MountedBoard board = new MountedBoard(
                    state.getValue(BreadboardBlock.ATTACH),
                    state.getValue(BreadboardBlock.FACING),
                    tag.getInt("OffU"),
                    tag.getInt("OffV")
            );
            board.state.load(tag.getCompound("Board"), registries);
            boards.add(board);
        }
        ListTag linkTags = tag.getList("Links", Tag.TAG_COMPOUND);
        for (int i = 0; i < linkTags.size(); i++) {
            CompoundTag linkTag = linkTags.getCompound(i);
            try {
                links.add(new CrossJumper(
                        linkTag.getInt("A"),
                        linkTag.getInt("HA"),
                        linkTag.getInt("B"),
                        linkTag.getInt("HB"),
                        linkTag.getInt("Color")
                ));
            } catch (IllegalArgumentException ignored) {
                // Skip a corrupt cross-board jumper.
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.computerworks.breadboard");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new BreadboardMenu(containerId, inventory, this, openBoard);
    }

    public static final class MountedBoard {
        public final Direction attach;
        public final Direction facing;
        public int offsetU;
        public int offsetV;
        public final BreadboardState state = new BreadboardState();
        private final Deque<BreadboardState> undo = new ArrayDeque<>();
        private final Deque<BreadboardState> redo = new ArrayDeque<>();

        MountedBoard(Direction attach, Direction facing, int offsetU, int offsetV) {
            this.attach = attach;
            this.facing = facing;
            this.offsetU = offsetU;
            this.offsetV = offsetV;
        }

        public BreadboardMount.Box box() {
            return BreadboardMount.box(attach, facing, offsetU, offsetV);
        }

        void pushUndo(BreadboardState snapshot) {
            undo.push(snapshot);
            while (undo.size() > 64) {
                undo.removeLast();
            }
            redo.clear();
        }

        boolean undo(HolderLookup.Provider registries) {
            if (undo.isEmpty() || registries == null) {
                return false;
            }
            redo.push(state.copy());
            state.load(undo.pop().save(registries), registries);
            return true;
        }

        boolean redo(HolderLookup.Provider registries) {
            if (redo.isEmpty() || registries == null) {
                return false;
            }
            undo.push(state.copy());
            state.load(redo.pop().save(registries), registries);
            return true;
        }
    }
}
