package harvestfestival.knowledge.client;

import harvestfestival.HarvestFestival;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.knowledge.CalendarGridModel;
import harvestfestival.knowledge.CalendarGridModel.CalendarMarker;
import harvestfestival.knowledge.CalendarGridModel.DayCell;
import harvestfestival.knowledge.CalendarGridModel.MarkerKind;
import harvestfestival.knowledge.CalendarGridModel.SeasonView;
import harvestfestival.knowledge.CalendarSnapshot;
import harvestfestival.knowledge.ChooseBirthdayPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Monthly seasonal calendar screen displaying festivals, met NPC birthdays, and one-time player birthday selection. */
public class CalendarScreen extends Screen {
    public static final Identifier CALENDAR_TEXTURE =
            Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "textures/gui/calendar.png");

    private static final int GUI_WIDTH = 226;
    private static final int HEADER_HEIGHT = 22;
    private static final int GRID_X_OFFSET = 10;
    private static final int GRID_WIDTH = 210;
    private static final int CELL_STRIDE = 30;
    private static final int CELL_SIZE = 26;
    private static final int ICON_CYCLE_TICKS = 60;

    private CalendarSnapshot snapshot;
    private SeasonView currentView;
    private @Nullable BirthdayDate pendingSelection;
    private boolean awaitingBirthdayResponse;
    private int iconCycleTicks;
    private int guiLeft;
    private int guiTop;
    private int rows;

    public CalendarScreen(CalendarSnapshot snapshot) {
        super(Component.translatable("block.harvestfestival.calendar"));
        this.snapshot = snapshot;
        this.currentView = SeasonView.ofDate(snapshot.currentDate());
    }

    public void updateSnapshot(CalendarSnapshot updated) {
        this.snapshot = updated;
        this.awaitingBirthdayResponse = false;
        if (!updated.canChooseBirthday()) {
            this.pendingSelection = null;
        }
        this.rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        this.iconCycleTicks++;
    }

    @Override
    protected void init() {
        this.rows = CalendarGridModel.rowCount(this.currentView.season(), this.currentView.year());
        int boardHeight = 20 + CELL_STRIDE * this.rows;
        int footerSpace = this.snapshot.canChooseBirthday() ? 26 : 16;
        this.guiLeft = (this.width - GUI_WIDTH) / 2;
        this.guiTop = Math.max(20, (this.height - (boardHeight + footerSpace)) / 2 + 8);

        if (this.currentView.canGoPrevious()) {
            this.addRenderableWidget(new NavArrowButton(
                    this.guiLeft + 30,
                    this.guiTop - 12,
                    39,
                    Component.translatable("harvestfestival.calendar.previous"),
                    () -> {
                        this.currentView = this.currentView.previous();
                        this.rebuildWidgets();
                    }));
        }

        this.addRenderableWidget(new NavArrowButton(
                this.guiLeft + 180,
                this.guiTop - 12,
                22,
                Component.translatable("harvestfestival.calendar.next"),
                () -> {
                    this.currentView = this.currentView.next();
                    this.rebuildWidgets();
                }));

        List<DayCell> cells = CalendarGridModel.buildMonth(this.currentView, this.snapshot);
        for (DayCell cell : cells) {
            int cellX = this.guiLeft + 14 + cell.column() * CELL_STRIDE;
            int cellY = this.guiTop + 24 + cell.row() * CELL_STRIDE;
            this.addRenderableWidget(new DayCellButton(cellX, cellY, cell));
        }

        if (this.snapshot.canChooseBirthday()) {
            Component buttonLabel = this.pendingSelection == null
                    ? Component.translatable("harvestfestival.calendar.birthday.select_prompt")
                    : Component.translatable(
                            "harvestfestival.calendar.birthday.confirm",
                            seasonComponent(this.pendingSelection.season().serializedName()),
                            this.pendingSelection.day());
            Button confirmButton = Button.builder(buttonLabel, button -> {
                        if (this.pendingSelection != null && !this.awaitingBirthdayResponse) {
                            this.awaitingBirthdayResponse = true;
                            button.active = false;
                            ClientPacketDistributor.sendToServer(new ChooseBirthdayPayload(this.pendingSelection));
                        }
                    })
                    .bounds(this.guiLeft + GRID_X_OFFSET, this.guiTop + 20 + CELL_STRIDE * this.rows + 5, GRID_WIDTH, 20)
                    .build();
            confirmButton.active = this.pendingSelection != null && !this.awaitingBirthdayResponse;
            this.addRenderableWidget(confirmButton);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                CALENDAR_TEXTURE,
                this.guiLeft,
                this.guiTop,
                0.0F,
                0.0F,
                GUI_WIDTH,
                HEADER_HEIGHT,
                256,
                256);

        for (int row = 0; row < this.rows; row++) {
            if (row == 0) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        CALENDAR_TEXTURE,
                        this.guiLeft + GRID_X_OFFSET,
                        this.guiTop + 22,
                        8.0F,
                        26.0F,
                        GRID_WIDTH,
                        26,
                        256,
                        256);
            } else {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        CALENDAR_TEXTURE,
                        this.guiLeft + GRID_X_OFFSET,
                        this.guiTop + 18 + CELL_STRIDE * row,
                        8.0F,
                        22.0F,
                        GRID_WIDTH,
                        CELL_STRIDE,
                        256,
                        256);
            }
        }

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                CALENDAR_TEXTURE,
                this.guiLeft + GRID_X_OFFSET,
                this.guiTop + 18 + CELL_STRIDE * this.rows,
                8.0F,
                52.0F,
                GRID_WIDTH,
                2,
                256,
                256);

        Component header = Component.translatable(
                "harvestfestival.calendar.header",
                seasonComponent(this.currentView.season().serializedName()),
                this.currentView.year());
        graphics.centeredText(this.font, header, this.guiLeft + 113, this.guiTop - 10, 0xFFFFFFFF);

        for (int col = 0; col < 7; col++) {
            Component weekday = Component.translatable(CalendarGridModel.weekdayShortKey(col));
            graphics.centeredText(this.font, weekday, this.guiLeft + 11 + col * CELL_STRIDE + 15, this.guiTop + 8, 0xFFF5EBD6);
        }

        this.snapshot.playerBirthday().ifPresent(birthday -> {
            Component label = Component.translatable(
                    "harvestfestival.calendar.birthday.current",
                    seasonComponent(birthday.season().serializedName()),
                    birthday.day());
            graphics.centeredText(
                    this.font,
                    label,
                    this.guiLeft + 115,
                    this.guiTop + 20 + CELL_STRIDE * this.rows + 6,
                    0xFFA5D6A7);
        });

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private static Component seasonComponent(String seasonKey) {
        return Component.translatable("harvestfestival.season." + seasonKey);
    }

    private static ItemStack iconFor(CalendarMarker marker) {
        return switch (marker.kind()) {
            case PLAYER_BIRTHDAY -> new ItemStack(Items.CAKE);
            case NPC_BIRTHDAY -> new ItemStack(Items.POPPY);
            case FESTIVAL -> {
                String path = marker.sourceId() == null ? "" : marker.sourceId().getPath();
                yield switch (path) {
                    case "new_years" -> new ItemStack(Items.FIREWORK_ROCKET);
                    case "cooking" -> new ItemStack(Items.BREAD);
                    case "chicken" -> new ItemStack(Items.EGG);
                    case "cow" -> new ItemStack(Items.MILK_BUCKET);
                    case "harvest" -> new ItemStack(Items.CAULDRON);
                    case "sheep" -> new ItemStack(Items.SHEARS);
                    case "starry_night" -> new ItemStack(Items.SPRUCE_SAPLING);
                    case "new_years_eve" -> new ItemStack(Items.BOWL);
                    default -> new ItemStack(Items.CLOCK);
                };
            }
        };
    }

    private static int dotColorFor(MarkerKind kind) {
        return switch (kind) {
            case PLAYER_BIRTHDAY -> 0xFF66BB6A;
            case FESTIVAL -> 0xFFFFD54F;
            case NPC_BIRTHDAY -> 0xFF4DD0E1;
        };
    }

    private final class NavArrowButton extends AbstractButton {
        private final int textureV;
        private final Component tooltip;
        private final Runnable onPressAction;

        NavArrowButton(int x, int y, int textureV, Component tooltip, Runnable onPressAction) {
            super(x, y, 12, 14, tooltip);
            this.textureV = textureV;
            this.tooltip = tooltip;
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int state = !this.active ? 0 : (this.isHoveredOrFocused() ? 2 : 1);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    CALENDAR_TEXTURE,
                    this.getX(),
                    this.getY(),
                    220.0F + state * 12.0F,
                    this.textureV,
                    this.getWidth(),
                    this.getHeight(),
                    256,
                    256);
            if (this.isHovered()) {
                graphics.setTooltipForNextFrame(CalendarScreen.this.font, this.tooltip, mouseX, mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            this.onPressAction.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class DayCellButton extends AbstractButton {
        private final DayCell cell;

        DayCellButton(int x, int y, DayCell cell) {
            super(x, y, CELL_SIZE, CELL_SIZE, Component.literal(Integer.toString(cell.day())));
            this.cell = cell;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (this.cell.isToday()) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        CALENDAR_TEXTURE,
                        this.getX() - 2,
                        this.getY() - 2,
                        10.0F,
                        54.0F,
                        CELL_SIZE,
                        CELL_SIZE,
                        256,
                        256);
            }

            if (CalendarScreen.this.snapshot.canChooseBirthday()
                    && CalendarScreen.this.pendingSelection != null
                    && CalendarScreen.this.pendingSelection.season() == CalendarScreen.this.currentView.season()
                    && CalendarScreen.this.pendingSelection.day() == this.cell.day()) {
                graphics.fill(this.getX() - 1, this.getY() - 1, this.getX() + 23, this.getY() + 23, 0x442E7D32);
                graphics.outline(this.getX() - 2, this.getY() - 2, CELL_SIZE, CELL_SIZE, 0xFF66BB6A);
            }

            if (this.isHoveredOrFocused()) {
                graphics.fill(this.getX(), this.getY(), this.getX() + 24, this.getY() + 24, 0x28FFFFFF);
            }

            graphics.text(
                    CalendarScreen.this.font,
                    Component.literal(Integer.toString(this.cell.day())).withStyle(ChatFormatting.BOLD),
                    this.getX() + 2,
                    this.getY(),
                    0xFFFFFFFF,
                    true);

            List<CalendarMarker> markers = this.cell.markers();
            if (!markers.isEmpty()) {
                int index = (CalendarScreen.this.iconCycleTicks / ICON_CYCLE_TICKS) % markers.size();
                graphics.item(iconFor(markers.get(index)), this.getX() + 8, this.getY() + 6);

                int dotX = this.getX() + 2;
                int dotY = this.getY() + 20;
                for (MarkerKind kind : MarkerKind.values()) {
                    if (markers.stream().anyMatch(m -> m.kind() == kind)) {
                        graphics.fill(dotX, dotY, dotX + 2, dotY + 2, dotColorFor(kind));
                        dotX += 3;
                    }
                }
            }

            if (this.isHovered()) {
                List<Component> lines = buildTooltipLines();
                graphics.setComponentTooltipForNextFrame(CalendarScreen.this.font, lines, mouseX, mouseY);
            }
        }

        private List<Component> buildTooltipLines() {
            List<Component> lines = new ArrayList<>();
            MutableComponent dateHeader = Component.translatable(
                    "harvestfestival.calendar.tooltip.date",
                    seasonComponent(CalendarScreen.this.currentView.season().serializedName()),
                    this.cell.day(),
                    Component.translatable(
                            "harvestfestival.weekday." + this.cell.date().weekday().name().toLowerCase(Locale.ROOT)));
            if (this.cell.isToday()) {
                dateHeader.append(" — ")
                        .append(Component.translatable("harvestfestival.calendar.tooltip.today")
                                .withStyle(ChatFormatting.YELLOW));
            }
            lines.add(dateHeader);

            for (CalendarMarker marker : this.cell.markers()) {
                switch (marker.kind()) {
                    case PLAYER_BIRTHDAY -> lines.add(
                            Component.literal("★ ")
                                    .append(Component.translatable(marker.labelKey()))
                                    .withStyle(ChatFormatting.GREEN));
                    case FESTIVAL -> lines.add(
                            Component.literal("✦ ")
                                    .append(Component.translatable(marker.labelKey()))
                                    .withStyle(ChatFormatting.GOLD));
                    case NPC_BIRTHDAY -> lines.add(
                            Component.literal("♥ ")
                                    .append(Component.translatable(
                                            "harvestfestival.npc.tooltip.birthday",
                                            Component.translatable(marker.labelKey())))
                                    .withStyle(ChatFormatting.AQUA));
                }
            }

            if (CalendarScreen.this.snapshot.canChooseBirthday()) {
                lines.add(Component.translatable("harvestfestival.calendar.tooltip.select_birthday")
                        .withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (CalendarScreen.this.snapshot.canChooseBirthday() && !CalendarScreen.this.awaitingBirthdayResponse) {
                CalendarScreen.this.pendingSelection =
                        new BirthdayDate(CalendarScreen.this.currentView.season(), this.cell.day());
                CalendarScreen.this.rebuildWidgets();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
