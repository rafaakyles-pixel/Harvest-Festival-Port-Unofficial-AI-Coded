package harvestfestival.knowledge.client;

import harvestfestival.core.HfCore;
import harvestfestival.knowledge.LetterActionPayload;
import harvestfestival.knowledge.LetterSnapshot;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Reading screen for mailbox letters over the original MIT letter.png parchment texture. */
final class LetterScreen extends Screen {
    static final Identifier LETTER_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/letter.png");
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 200;
    private static final int TEXTURE_SIZE = 256;
    private static final int TEXT_OFFSET_X = 15;
    private static final int TEXT_OFFSET_Y = 15;
    private static final int TEXT_WRAP_WIDTH = 142;
    private static final int INK_COLOR = 0xFF404040;

    private final LetterSnapshot snapshot;
    private int guiLeft;
    private int guiTop;

    LetterScreen(LetterSnapshot snapshot) {
        super(Component.translatable("harvestfestival.letter.screen.title"));
        this.snapshot = snapshot;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - PANEL_WIDTH) / 2;
        this.guiTop = (this.height - PANEL_HEIGHT) / 2;

        this.addRenderableWidget(new LetterButton(
                this.guiLeft + 140,
                this.guiTop + 165,
                20,
                16,
                0,
                Component.translatable("harvestfestival.letter.accept"),
                () -> sendAction(true)));

        if (this.snapshot.rejectable()) {
            this.addRenderableWidget(new LetterButton(
                    this.guiLeft + 120,
                    this.guiTop + 165,
                    14,
                    16,
                    20,
                    Component.translatable("harvestfestival.letter.reject"),
                    () -> sendAction(false)));
        }
    }

    private void sendAction(boolean accept) {
        ClientPacketDistributor.sendToServer(new LetterActionPayload(this.snapshot.id(), accept));
        this.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                LETTER_TEXTURE,
                this.guiLeft,
                this.guiTop,
                0.0F,
                0.0F,
                PANEL_WIDTH,
                PANEL_HEIGHT,
                TEXTURE_SIZE,
                TEXTURE_SIZE);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        List<FormattedCharSequence> lines =
                this.font.split(Component.translatable(this.snapshot.textKey()), TEXT_WRAP_WIDTH);
        int y = this.guiTop + TEXT_OFFSET_Y;
        for (FormattedCharSequence line : lines) {
            graphics.text(this.font, line, this.guiLeft + TEXT_OFFSET_X, y, INK_COLOR, false);
            y += this.font.lineHeight;
        }
    }

    private final class LetterButton extends AbstractButton {
        private final int textureU;
        private final Component tooltip;
        private final Runnable onPressAction;

        LetterButton(int x, int y, int width, int height, int textureU, Component tooltip, Runnable onPressAction) {
            super(x, y, width, height, tooltip);
            this.textureU = textureU;
            this.tooltip = tooltip;
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            float v = this.isHoveredOrFocused() ? 240.0F : 224.0F;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LETTER_TEXTURE,
                    this.getX(),
                    this.getY(),
                    this.textureU,
                    v,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            if (this.isHovered()) {
                graphics.setTooltipForNextFrame(LetterScreen.this.font, this.tooltip, mouseX, mouseY);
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
