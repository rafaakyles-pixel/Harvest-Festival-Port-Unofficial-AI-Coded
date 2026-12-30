package harvestfestival.quests.client;

import harvestfestival.core.HfCore;
import harvestfestival.quests.AcceptDailyQuestPayload;
import harvestfestival.quests.OpenQuestBoardPayload;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Reading and acceptance screen for the town Quest Board over the original MIT sign.png texture. */
final class QuestBoardScreen extends Screen {
    static final Identifier SIGN_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/sign.png");
    private static final int PANEL_WIDTH = 226;
    private static final int PANEL_HEIGHT = 200;
    private static final int TEXTURE_SIZE = 256;
    private static final int TEXT_OFFSET_X = 42;
    private static final int TEXT_OFFSET_Y = 38;
    private static final int TEXT_WRAP_WIDTH = 142;
    private static final int INK_COLOR = 0xFF404040;

    private OpenQuestBoardPayload snapshot;
    private int guiLeft;
    private int guiTop;
    private boolean acceptedPending;

    QuestBoardScreen(OpenQuestBoardPayload snapshot) {
        super(Component.translatable("harvestfestival.quest.board.screen.title"));
        this.snapshot = snapshot;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    void updateSnapshot(OpenQuestBoardPayload snapshot) {
        this.snapshot = snapshot;
        this.acceptedPending = false;
        this.rebuildWidgets();
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - PANEL_WIDTH) / 2;
        this.guiTop = (this.height - PANEL_HEIGHT) / 2;

        if (this.snapshot.hasQuest() && !this.acceptedPending) {
            this.addRenderableWidget(new StartQuestButton(
                    this.guiLeft + 78,
                    this.guiTop + 152,
                    70,
                    30,
                    Component.translatable("harvestfestival.quest.board.accept"),
                    this::acceptQuest));
        }
    }

    private void acceptQuest() {
        if (this.acceptedPending || !this.snapshot.hasQuest()) {
            return;
        }
        this.acceptedPending = true;
        ClientPacketDistributor.sendToServer(new AcceptDailyQuestPayload(this.snapshot.boardPos()));
        this.rebuildWidgets();
    }

    private String resolveBodyText() {
        String key = this.snapshot.bodyKey();
        if (key.isEmpty()) {
            return "";
        }
        Language lang = Language.getInstance();
        String template = lang.getOrDefault(key);
        List<String> args = this.snapshot.bodyArgs();
        if (args.isEmpty()) {
            return template;
        }
        Object[] resolved = new Object[args.size()];
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            resolved[i] = lang.has(arg) ? lang.getOrDefault(arg) : arg;
        }
        try {
            return String.format(Locale.ROOT, template, resolved);
        } catch (IllegalFormatException ex) {
            return template;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                SIGN_TEXTURE,
                this.guiLeft,
                this.guiTop,
                0.0F,
                0.0F,
                PANEL_WIDTH,
                PANEL_HEIGHT,
                TEXTURE_SIZE,
                TEXTURE_SIZE);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        String body = resolveBodyText();
        int y = this.guiTop + TEXT_OFFSET_Y;
        for (String paragraph : body.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                y += this.font.lineHeight;
                continue;
            }
            List<FormattedCharSequence> lines = this.font.split(Component.literal(paragraph), TEXT_WRAP_WIDTH);
            for (FormattedCharSequence line : lines) {
                graphics.text(this.font, line, this.guiLeft + TEXT_OFFSET_X, y, INK_COLOR, false);
                y += this.font.lineHeight;
            }
        }
    }

    private final class StartQuestButton extends AbstractButton {
        private final Component tooltip;
        private final Runnable onPressAction;

        StartQuestButton(int x, int y, int width, int height, Component tooltip, Runnable onPressAction) {
            super(x, y, width, height, tooltip);
            this.tooltip = tooltip;
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            float u = this.isHoveredOrFocused() ? 70.0F : 0.0F;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    SIGN_TEXTURE,
                    this.getX(),
                    this.getY(),
                    u,
                    226.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            if (this.isHovered()) {
                graphics.setTooltipForNextFrame(QuestBoardScreen.this.font, this.tooltip, mouseX, mouseY);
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
}
