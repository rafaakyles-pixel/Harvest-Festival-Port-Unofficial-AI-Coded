package harvestfestival.npcs.client;

import harvestfestival.npcs.OpenNpcChatPayload;
import java.util.ArrayList;
import java.util.IllegalFormatException;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** Paginated NPC dialogue screen reusing the original chatbox texture. */
public class NpcChatScreen extends Screen {
    private static final Identifier CHATBOX_TEXTURE =
            Identifier.parse("harvestfestival:textures/gui/chatbox.png");
    private static final int BOX_WIDTH = 256;
    private static final int BOX_HEIGHT = 51;
    private static final int MAX_LINES_PER_PAGE = 4;
    private static final int TEXT_WRAP_WIDTH = 220;

    private final OpenNpcChatPayload payload;
    private List<List<FormattedCharSequence>> pages = List.of();
    private int pageIndex;
    private String activeDialogueKey;

    public NpcChatScreen(OpenNpcChatPayload payload) {
        super(Component.translatable(payload.npcNameKey()));
        this.payload = payload;
        this.activeDialogueKey = payload.dialogueKey();
    }

    @Override
    protected void init() {
        rebuildPages();
        if (payload.hasWeatherButton()) {
            int boxX = (this.width - BOX_WIDTH) / 2;
            int boxY = this.height - BOX_HEIGHT - 24;
            this.addRenderableWidget(Button.builder(
                            Component.translatable("harvestfestival.npc.tooltip.weather"),
                            btn -> {
                                this.activeDialogueKey = payload.weatherDialogueKey();
                                this.pageIndex = 0;
                                rebuildPages();
                            })
                    .bounds(boxX + BOX_WIDTH - 68, boxY - 22, 68, 20)
                    .build());
        }
    }

    private void rebuildPages() {
        String formatted = formatText(this.activeDialogueKey);
        List<FormattedCharSequence> wrapped = this.font.split(Component.literal(formatted), TEXT_WRAP_WIDTH);
        List<List<FormattedCharSequence>> built = new ArrayList<>();
        for (int i = 0; i < wrapped.size(); i += MAX_LINES_PER_PAGE) {
            built.add(wrapped.subList(i, Math.min(i + MAX_LINES_PER_PAGE, wrapped.size())));
        }
        if (built.isEmpty()) {
            built.add(List.of());
        }
        this.pages = built;
    }

    private String formatText(String key) {
        String raw = I18n.get(key);
        String noLover = I18n.get("harvestfestival.nolover");
        String npcName = I18n.get(payload.npcNameKey());
        try {
            return String.format(raw, payload.playerGold(), noLover, noLover, payload.playerName(), npcName);
        } catch (IllegalFormatException ex) {
            return raw;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int boxX = (this.width - BOX_WIDTH) / 2;
        int boxY = this.height - BOX_HEIGHT - 24;

        graphics.blit(RenderPipelines.GUI_TEXTURED, CHATBOX_TEXTURE,
                boxX, boxY, 0.0F, 150.0F, BOX_WIDTH, BOX_HEIGHT, 256, 256);

        graphics.text(this.font, this.title, boxX + 12, boxY - 12, 0xFFFFFFFF, true);

        List<FormattedCharSequence> current = pages.get(Math.min(pageIndex, pages.size() - 1));
        for (int i = 0; i < current.size(); i++) {
            graphics.text(this.font, current.get(i), boxX + 16, boxY + 8 + (i * 10), 0xFFFFFFFF, true);
        }

        if (pages.size() > 1) {
            String pageLabel = (pageIndex + 1) + "/" + pages.size();
            graphics.text(this.font, pageLabel, boxX + BOX_WIDTH - 32, boxY + BOX_HEIGHT - 12, 0xFFCCCCCC, true);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 0) {
            advanceOrClose();
            return true;
        }
        if (event.button() == 1 && pageIndex > 0) {
            pageIndex--;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 257 || event.key() == 32) { // Enter or Space
            advanceOrClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private void advanceOrClose() {
        if (pageIndex + 1 < pages.size()) {
            pageIndex++;
        } else {
            this.onClose();
        }
    }
}
