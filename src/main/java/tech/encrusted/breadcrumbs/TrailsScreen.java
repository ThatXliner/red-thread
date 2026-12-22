package tech.encrusted.breadcrumbs;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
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

import java.util.Arrays;

/** Lists the trails of the current world and dimension, like a waypoint manager. */
final class TrailsScreen extends Screen {
    private static final int ROW_HEIGHT = 26;
    private static final int ROW_WIDTH = 310;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int RED = 0xFFFF5555;

    private final TrailSession session;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 33, 60);
    private TrailList list;
    private EditBox nameBox;
    private Button colorButton;
    private Button visibleButton;
    private Button recordButton;
    private Button deleteButton;

    TrailsScreen(TrailSession session) {
        super(Component.translatable("breadcrumbs.menu.title"));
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
        nameBox = editRow.addChild(new EditBox(font, 150, 20, Component.translatable("breadcrumbs.menu.name")));
        nameBox.setMaxLength(48);
        nameBox.setHint(Component.translatable("breadcrumbs.menu.name"));
        nameBox.setResponder(this::rename);
        colorButton = editRow.addChild(Button.builder(Component.translatable("breadcrumbs.menu.color"), b -> cycleColor()).width(76).build());
        visibleButton = editRow.addChild(Button.builder(Component.empty(), b -> toggleVisible()).width(76).build());

        LinearLayout actionRow = footer.addChild(LinearLayout.horizontal().spacing(4));
        actionRow.addChild(Button.builder(Component.translatable("breadcrumbs.menu.new"), b -> newTrail()).width(76).build());
        recordButton = actionRow.addChild(Button.builder(Component.empty(), b -> toggleRecording()).width(76).build());
        deleteButton = actionRow.addChild(Button.builder(Component.translatable("breadcrumbs.menu.delete"), b -> confirmDelete()).width(72).build());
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
        recordButton.setMessage(Component.translatable(recordingThis ? "breadcrumbs.menu.stop" : "breadcrumbs.menu.record"));
        visibleButton.setMessage(Component.translatable(any && !e.visible ? "breadcrumbs.menu.show" : "breadcrumbs.menu.hide"));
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
        }, Component.translatable("breadcrumbs.menu.delete_title", e.name),
                Component.translatable("breadcrumbs.menu.delete_message", e.trail.totalPoints())));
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
                int x = getContentX() + 2;
                int y = getContentY() + 2;
                int color = Config.argb(entry.color, 0xFF00E5FF);
                graphics.fill(x, y, x + 10, y + 18, entry.visible ? color : (color & 0x00FFFFFF) | 0x50000000);
                int textX = x + 16;
                graphics.text(font, entry.name, textX, y, entry.visible ? 0xFFFFFFFF : GRAY);

                Component tag = null;
                if (session.active() == entry) {
                    tag = session.recording()
                            ? Component.translatable("breadcrumbs.menu.tag_recording").withColor(RED)
                            : Component.translatable("breadcrumbs.menu.tag_selected").withColor(GRAY);
                } else if (!entry.visible) {
                    tag = Component.translatable("breadcrumbs.menu.tag_hidden").withColor(GRAY);
                }
                if (tag != null) {
                    graphics.text(font, tag, getContentRight() - 2 - font.width(tag), y, -1);
                }

                double[] start = entry.trail.first();
                String away = "-";
                if (start != null && minecraft.player != null) {
                    away = String.valueOf(Math.round(minecraft.player.position().distanceTo(new Vec3(start[0], start[1], start[2]))));
                }
                graphics.text(font, Component.translatable("breadcrumbs.menu.details",
                        entry.trail.totalPoints(), Math.round(entry.trail.length()), away), textX, y + 10, GRAY);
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
