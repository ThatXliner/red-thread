package io.github.thatxliner.redthread;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Lists the trails of the current world and dimension, like a waypoint manager. */
final class TrailsScreen extends Screen {
    private static final int ROW_HEIGHT = 26;
    private static final int ROW_WIDTH = 310;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int RED = 0xFFFF5555;

    private final TrailSession session;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 33, 84);
    private TrailList list;
    private EditBox nameBox;
    private Button colorButton;
    private Button visibleButton;
    private Button recordButton;
    private Button deleteButton;
    private static final List<Float> WIDTHS = List.of(1f, 2f, 3f, 4f, 6f, 8f);

    TrailsScreen(TrailSession session) {
        super(Component.translatable("redthread.menu.title"));
        this.session = session;
    }

    @Override
    protected void init() {
        LinearLayout header = layout.addToHeader(LinearLayout.vertical().spacing(2));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(getTitle(), font));
        header.addChild(new StringWidget(Component.literal(session.dimension).withColor(GRAY), font));

        list = layout.addToContents(new TrailList());

        LinearLayout footer = layout.addToFooter(LinearLayout.vertical().spacing(4));
        LinearLayout editRow = footer.addChild(LinearLayout.horizontal().spacing(4));
        nameBox = editRow.addChild(new EditBox(font, 150, 20, Component.translatable("redthread.menu.name")));
        nameBox.setMaxLength(48);
        nameBox.setHint(Component.translatable("redthread.menu.name"));
        nameBox.setResponder(this::rename);
        colorButton = editRow.addChild(Button.builder(Component.translatable("redthread.menu.color"), b -> cycleColor()).width(76).build());
        visibleButton = editRow.addChild(Button.builder(Component.empty(), b -> toggleVisible()).width(76).build());

        // Display settings for every trail; the same values as config/redthread.json.
        LinearLayout displayRow = footer.addChild(LinearLayout.horizontal().spacing(4));
        Config config = RedThread.config();
        CycleButton<Boolean> throughWalls = CycleButton.onOffBuilder(config.renderThroughWalls)
                .withTooltip(v -> Tooltip.create(Component.translatable("redthread.config.renderThroughWalls.tooltip")))
                .create(Component.translatable("redthread.menu.through_walls"), (b, on) -> {
                    config.renderThroughWalls = on;
                    config.save();
                });
        throughWalls.setWidth(153);
        displayRow.addChild(throughWalls);
        List<Float> widths = new ArrayList<>(WIDTHS);
        if (!widths.contains(config.lineWidth)) {
            widths.add(config.lineWidth);
            widths.sort(null);
        }
        CycleButton<Float> width = CycleButton.<Float>builder(w -> Component.literal(w == Math.round(w) ? String.valueOf(Math.round(w)) : String.valueOf(w)), config.lineWidth)
                .withValues(widths)
                .withTooltip(v -> Tooltip.create(Component.translatable("redthread.config.lineWidth.tooltip")))
                .create(Component.translatable("redthread.menu.width"), (b, w) -> {
                    config.lineWidth = w;
                    config.save();
                });
        width.setWidth(153);
        displayRow.addChild(width);

        LinearLayout actionRow = footer.addChild(LinearLayout.horizontal().spacing(4));
        actionRow.addChild(Button.builder(Component.translatable("redthread.menu.new"), b -> newTrail()).width(76).build());
        recordButton = actionRow.addChild(Button.builder(Component.empty(), b -> toggleRecording()).width(76).build());
        deleteButton = actionRow.addChild(Button.builder(Component.translatable("redthread.menu.delete"), b -> confirmDelete()).width(72).build());
        actionRow.addChild(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).width(72).build());

        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
        list.refresh(session.active());
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        if (list != null) {
            list.updateSize(width, layout);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private TrailSession.Entry selected() {
        TrailList.Row row = list.getSelected();
        return row == null ? null : row.entry;
    }

    private void updateButtons() {
        TrailSession.Entry e = selected();
        boolean any = e != null;
        nameBox.active = any;
        nameBox.setEditable(any);
        colorButton.active = any;
        visibleButton.active = any;
        deleteButton.active = any;
        recordButton.active = any;
        boolean recordingThis = any && session.recording() && session.active() == e;
        recordButton.setMessage(Component.translatable(recordingThis ? "redthread.menu.stop" : "redthread.menu.record"));
        visibleButton.setMessage(Component.translatable(any && !e.visible ? "redthread.menu.show" : "redthread.menu.hide"));
        if (any && !nameBox.getValue().equals(e.name)) {
            nameBox.setValue(e.name);
        } else if (!any) {
            nameBox.setValue("");
        }
    }

    private void rename(String name) {
        TrailSession.Entry e = selected();
        if (e != null && !name.isBlank() && !name.equals(e.name)) {
            e.name = name.strip();
            session.saveMeta();
        }
    }

    private void cycleColor() {
        TrailSession.Entry e = selected();
        int i = Arrays.asList(TrailSession.PALETTE).indexOf(e.color);
        e.color = TrailSession.PALETTE[(i + 1) % TrailSession.PALETTE.length];
        session.saveMeta();
    }

    private void toggleVisible() {
        TrailSession.Entry e = selected();
        e.visible = !e.visible;
        session.saveMeta();
        updateButtons();
    }

    private void newTrail() {
        TrailSession.Entry e = session.newTrail();
        session.setActive(e);
        session.setRecording(true);
        list.refresh(e);
        setFocused(nameBox);
        nameBox.moveCursorToEnd(false);
        nameBox.setHighlightPos(0);
    }

    private void toggleRecording() {
        TrailSession.Entry e = selected();
        if (session.recording() && session.active() == e) {
            session.setRecording(false);
        } else {
            session.setActive(e);
            session.setRecording(true);
        }
        session.save();
        updateButtons();
    }

    private void confirmDelete() {
        TrailSession.Entry e = selected();
        minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                session.delete(e);
            }
            minecraft.gui.setScreen(this);
        }, Component.translatable("redthread.menu.delete_title", e.name),
                Component.translatable("redthread.menu.delete_message", e.trail.totalPoints())));
    }

    private final class TrailList extends ObjectSelectionList<TrailList.Row> {
        TrailList() {
            super(TrailsScreen.this.minecraft, TrailsScreen.this.width, layout.getContentHeight(), layout.getHeaderHeight(), ROW_HEIGHT);
        }

        void refresh(TrailSession.Entry select) {
            replaceEntries(session.trails().stream().map(Row::new).toList());
            setSelected(children().stream().filter(r -> r.entry == select).findFirst()
                    .orElse(children().isEmpty() ? null : children().getFirst()));
        }

        @Override
        public void setSelected(Row row) {
            super.setSelected(row);
            updateButtons();
        }

        @Override
        public int getRowWidth() {
            return ROW_WIDTH;
        }

        private final class Row extends ObjectSelectionList.Entry<Row> {
            final TrailSession.Entry entry;

            Row(TrailSession.Entry entry) {
                this.entry = entry;
            }

            @Override
            public Component getNarration() {
                return Component.literal(entry.name);
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
                int x = getContentX() + 3;
                int y = getContentY() + 2;
                int right = getContentRight() - 3;
                boolean recordingThis = session.recording() && session.active() == entry;
                Badge.draw(graphics, font, x, y + 3, Config.argb(entry.color, 0xFF00E5FF), Badge.initials(entry.name),
                        recordingThis, !entry.visible);
                int textX = x + Badge.SIZE + 7;
                graphics.text(font, entry.name, textX, y, entry.visible ? 0xFFFFFFFF : GRAY);

                double[] start = entry.trail.first();
                if (start != null && minecraft.player != null) {
                    String away = Math.round(minecraft.player.position().distanceTo(new Vec3(start[0], start[1], start[2]))) + "m";
                    graphics.text(font, away, right - font.width(away), y, entry.visible ? 0xFFFFFFFF : GRAY);
                }

                graphics.text(font, Component.translatable("redthread.menu.details",
                        Math.round(entry.trail.length()), entry.trail.totalPoints()), textX, y + 11, GRAY);
                Component tag = null;
                if (recordingThis) {
                    tag = Component.translatable("redthread.menu.tag_recording").withColor(RED);
                } else if (session.active() == entry) {
                    tag = Component.translatable("redthread.menu.tag_selected").withColor(GRAY);
                } else if (!entry.visible) {
                    tag = Component.translatable("redthread.menu.tag_hidden").withColor(GRAY);
                }
                if (tag != null) {
                    graphics.text(font, tag, right - font.width(tag), y + 11, -1);
                }
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                if (!event.isLeftMouse()) {
                    return false;
                }
                setSelected(this);
                return true;
            }
        }
    }
}
