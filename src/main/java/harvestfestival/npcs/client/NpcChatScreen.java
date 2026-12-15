package harvestfestival.npcs.client;

import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.npcs.GiveNpcGiftPayload;
import harvestfestival.npcs.NpcChatHooks;
import harvestfestival.npcs.NpcDialogueText;
import harvestfestival.npcs.OpenNpcChatPayload;
import harvestfestival.player.RelationshipData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Paginated NPC dialogue screen reusing the original chatbox texture. */
public class NpcChatScreen extends Screen {
    private static final Identifier CHATBOX_TEXTURE =
            Identifier.parse("harvestfestival:textures/gui/chatbox.png");
    private static final Identifier HEART_CONTAINER_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/full");
    private static final int BOX_WIDTH = 256;
    private static final int BOX_HEIGHT = 51;
    private static final int MAX_LINES_PER_PAGE = 4;
    private static final int TEXT_WRAP_WIDTH = 220;
    private static final int HEART_SIZE = 9;
    private static final int HEART_SPACING = 9;

    private final OpenNpcChatPayload payload;
    private List<List<FormattedCharSequence>> pages = List.of();
    private int pageIndex;
    private boolean showingInfoDialogue;
    private boolean showingShopClosedDialogue;
    private boolean previewingQuestOffer;
    private boolean suppressCloseNotify;

    public NpcChatScreen(OpenNpcChatPayload payload) {
        super(Component.translatable(payload.npcNameKey()));
        this.payload = payload;
    }

    int entityId() {
        return payload.entityId();
    }

    void suppressCloseNotify() {
        this.suppressCloseNotify = true;
    }

    @Override
    protected void init() {
        rebuildPages();
        int boxX = (this.width - BOX_WIDTH) / 2;
        int boxY = this.height - BOX_HEIGHT - 24;
        int nextButtonY = boxY - 22;
        if (payload.hasQuestButton()) {
            Identifier questId = Identifier.tryParse(payload.questId());
            if (questId != null) {
                boolean showPreviewFirst = payload.hasQuestPreview() && !previewingQuestOffer;
                Component questLabel = showPreviewFirst
                        ? Component.translatable(payload.questButtonLabelKey())
                        : payload.hasQuestPreview()
                                ? Component.translatable("harvestfestival.npc.tooltip.quest.accept")
                                : Component.translatable(payload.questButtonLabelKey());
                int questWidth = Math.min(130, Math.max(72, this.font.width(questLabel) + 12));
                Button.Builder questBtn = Button.builder(
                                questLabel,
                                btn -> {
                                    if (showPreviewFirst) {
                                        this.previewingQuestOffer = true;
                                        this.showingInfoDialogue = false;
                                        this.showingShopClosedDialogue = false;
                                        this.pageIndex = 0;
                                        this.rebuildWidgets();
                                    } else {
                                        btn.active = false;
                                        NpcChatHooks.createQuestActionPayload(payload.entityId(), questId)
                                                .ifPresent(ClientPacketDistributor::sendToServer);
                                    }
                                })
                        .bounds(boxX + BOX_WIDTH - questWidth, nextButtonY, questWidth, 20);
                if (payload.hasQuestTitle()) {
                    questBtn.tooltip(Tooltip.create(Component.translatable(payload.questTitleKey())));
                }
                this.addRenderableWidget(questBtn.build());
                nextButtonY -= 22;
            }
        }
        if (payload.shopOpen()) {
            Component shopLabel = Component.translatable("harvestfestival.npc.tooltip.shop");
            int shopWidth = Math.min(130, Math.max(72, this.font.width(shopLabel) + 12));
            this.addRenderableWidget(Button.builder(
                            shopLabel,
                            btn -> {
                                btn.active = false;
                                this.suppressCloseNotify = true;
                                NpcChatHooks.createOpenShopPayload(payload.entityId())
                                        .ifPresent(ClientPacketDistributor::sendToServer);
                            })
                    .bounds(boxX + BOX_WIDTH - shopWidth, nextButtonY, shopWidth, 20)
                    .build());
            nextButtonY -= 22;
        } else if (payload.hasShopClosedDialogue()) {
            Component shopLabel = Component.translatable("harvestfestival.npc.tooltip.shop");
            int shopWidth = Math.min(130, Math.max(72, this.font.width(shopLabel) + 12));
            this.addRenderableWidget(Button.builder(
                            shopLabel,
                            btn -> {
                                this.showingShopClosedDialogue = true;
                                this.showingInfoDialogue = false;
                                this.previewingQuestOffer = false;
                                this.pageIndex = 0;
                                this.rebuildWidgets();
                            })
                    .bounds(boxX + BOX_WIDTH - shopWidth, nextButtonY, shopWidth, 20)
                    .build());
            nextButtonY -= 22;
        }
        boolean hasInfo = payload.hasInfoButton();
        if (hasInfo) {
            Component label = Component.translatable(payload.infoButtonLabelKey());
            int buttonWidth = Math.min(130, Math.max(72, this.font.width(label) + 12));
            this.addRenderableWidget(Button.builder(
                            label,
                            btn -> {
                                this.showingInfoDialogue = true;
                                this.showingShopClosedDialogue = false;
                                this.previewingQuestOffer = false;
                                this.pageIndex = 0;
                                this.rebuildWidgets();
                            })
                    .bounds(boxX + BOX_WIDTH - buttonWidth, nextButtonY, buttonWidth, 20)
                    .build());
            nextButtonY -= 22;
        }
        var player = Minecraft.getInstance().player;
        if (payload.giftable() && player != null && !player.getMainHandItem().isEmpty()) {
            Component giftLabel = Component.translatable("harvestfestival.npc.tooltip.gift");
            int giftWidth = Math.min(130, Math.max(72, this.font.width(giftLabel) + 12));
            this.addRenderableWidget(Button.builder(
                            giftLabel,
                            btn -> {
                                btn.active = false;
                                ClientPacketDistributor.sendToServer(new GiveNpcGiftPayload(payload.entityId()));
                            })
                    .bounds(boxX + BOX_WIDTH - giftWidth, nextButtonY, giftWidth, 20)
                    .build());
        }
    }

    private void rebuildPages() {
        String formatted;
        if (showingInfoDialogue) {
            formatted = formatInfoDialogue();
        } else if (showingShopClosedDialogue && payload.hasShopClosedDialogue()) {
            formatted = formatText(payload.shopClosedDialogueKey());
        } else if (previewingQuestOffer && payload.hasQuestPreview()) {
            formatted = formatText(payload.questPreviewDialogueKey());
        } else {
            formatted = formatText(payload.dialogueKey());
        }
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

    private String formatInfoDialogue() {
        if (payload.infoDialogueNumberArg() >= 0) {
            String raw = Language.getInstance().getOrDefault(payload.infoDialogueKey());
            return NpcDialogueText.formatSingleArg(raw, payload.infoDialogueNumberArg());
        }
        return formatText(payload.infoDialogueKey());
    }

    private String formatText(String key) {
        Language lang = Language.getInstance();
        String raw = lang.getOrDefault(key);
        String noLover = lang.getOrDefault("harvestfestival.nolover");
        String playerLover = payload.hasPlayerSpouse() ? lang.getOrDefault(payload.playerSpouseNameKey()) : noLover;
        String npcLover = payload.marriedToNpc() ? payload.playerName() : noLover;
        String npcName = lang.getOrDefault(payload.npcNameKey());
        return NpcDialogueText.format(raw, payload.playerGold(), playerLover, npcLover, payload.playerName(), npcName);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        super.removed();
        if (!suppressCloseNotify) {
            ClientPacketDistributor.sendToServer(new CloseNpcChatPayload(payload.entityId()));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int boxX = (this.width - BOX_WIDTH) / 2;
        int boxY = this.height - BOX_HEIGHT - 24;

        graphics.blit(RenderPipelines.GUI_TEXTURED, CHATBOX_TEXTURE,
                boxX, boxY, 0.0F, 150.0F, BOX_WIDTH, BOX_HEIGHT, 256, 256);

        int filledHearts = RelationshipData.heartsFor(payload.relationshipPoints());
        int heartsX = boxX + 12;
        int heartsY = boxY - 24;
        for (int i = 0; i < RelationshipData.MAX_HEARTS; i++) {
            int x = heartsX + (i * HEART_SPACING);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER_SPRITE, x, heartsY, HEART_SIZE, HEART_SIZE);
            if (i < filledHearts) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL_SPRITE, x, heartsY, HEART_SIZE, HEART_SIZE);
            }
        }

        graphics.text(this.font, this.title, boxX + 12, boxY - 12, 0xFFFFFFFF, true);
        if (payload.marriedToNpc()) {
            Component spouseBadge = Component.translatable("harvestfestival.npc.spouse_badge");
            graphics.text(this.font, spouseBadge, boxX + 12 + this.font.width(this.title) + 6, boxY - 12, 0xFFFF80AB, true);
        }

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
