package harvestfestival.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Synchronizes server datapack tool action rules to the client so tool wireframes match server filtering. */
public final class ToolActionSync {
    public record SyncedRule(
            Identifier id,
            String action,
            Identifier targetTag,
            boolean requiresAir,
            Map<String, String> requiredProperties,
            Identifier resultBlock,
            Map<String, String> resultProperties
    ) {
        public static final Codec<SyncedRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("id").forGetter(SyncedRule::id),
                Codec.STRING.fieldOf("action").forGetter(SyncedRule::action),
                Identifier.CODEC.fieldOf("target_tag").forGetter(SyncedRule::targetTag),
                Codec.BOOL.fieldOf("requires_air").forGetter(SyncedRule::requiresAir),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("required_properties")
                        .forGetter(SyncedRule::requiredProperties),
                Identifier.CODEC.fieldOf("result_block").forGetter(SyncedRule::resultBlock),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("result_properties")
                        .forGetter(SyncedRule::resultProperties)
        ).apply(instance, SyncedRule::new));

        public SyncedRule {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(action, "action");
            Objects.requireNonNull(targetTag, "targetTag");
            Objects.requireNonNull(resultBlock, "resultBlock");
            requiredProperties = requiredProperties == null ? Map.of() : Map.copyOf(requiredProperties);
            resultProperties = resultProperties == null ? Map.of() : Map.copyOf(resultProperties);
        }

        static SyncedRule fromRule(ToolActionRules.Rule rule) {
            BlockState resultState = rule.result();
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(resultState.getBlock());
            return new SyncedRule(
                    rule.id(),
                    rule.action().name().toLowerCase(Locale.ROOT),
                    rule.targetTag().location(),
                    rule.requiresAir(),
                    rule.required(),
                    blockId,
                    extractProperties(resultState)
            );
        }

        ToolActionRules.Rule toRule() {
            ToolAction parsedAction = ToolAction.valueOf(action.toUpperCase(Locale.ROOT));
            TagKey<Block> tag = TagKey.create(Registries.BLOCK, targetTag);
            Block block = BuiltInRegistries.BLOCK.getOptional(resultBlock)
                    .orElseThrow(() -> new IllegalArgumentException("unknown block " + resultBlock));
            BlockState state = block.defaultBlockState();
            for (var entry : resultProperties.entrySet()) {
                state = ToolActionRules.withProperty(state, entry.getKey(), entry.getValue());
            }
            return new ToolActionRules.Rule(id, parsedAction, tag, requiresAir, requiredProperties, state);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static Map<String, String> extractProperties(BlockState state) {
            var map = new java.util.HashMap<String, String>();
            for (net.minecraft.world.level.block.state.properties.Property prop : state.getProperties()) {
                Comparable value = state.getValue(prop);
                map.put(prop.getName(), prop.getName(value));
            }
            return Map.copyOf(map);
        }
    }

    public record Snapshot(List<SyncedRule> rules) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "tool_actions_sync"));

        public static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                SyncedRule.CODEC.listOf().fieldOf("rules").forGetter(Snapshot::rules)
        ).apply(instance, Snapshot::new));

        public Snapshot {
            rules = rules == null ? List.of() : List.copyOf(rules);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static volatile List<ToolActionRules.Rule> clientRules = List.of();

    private ToolActionSync() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ToolActionSync::registerPayloads);
        NeoForge.EVENT_BUS.addListener(ToolActionSync::onDatapackSync);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                Snapshot.TYPE,
                ByteBufCodecs.fromCodec(Snapshot.CODEC),
                (message, context) -> context.enqueueWork(() -> applyClientSnapshot(message))
        );
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        Snapshot snapshot = buildServerSnapshot();
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, snapshot));
    }

    public static Snapshot buildServerSnapshot() {
        List<SyncedRule> list = ToolActionRules.INSTANCE.rules().stream()
                .map(SyncedRule::fromRule)
                .toList();
        return new Snapshot(list);
    }

    static void applyClientSnapshot(Snapshot snapshot) {
        if (snapshot == null || snapshot.rules().isEmpty()) {
            clientRules = List.of();
            return;
        }
        var parsed = new java.util.ArrayList<ToolActionRules.Rule>(snapshot.rules().size());
        for (SyncedRule synced : snapshot.rules()) {
            try {
                parsed.add(synced.toRule());
            } catch (RuntimeException ignored) {
                // Skip invalid synced entry defensively.
            }
        }
        clientRules = List.copyOf(parsed);
    }

    static List<ToolActionRules.Rule> clientRules() {
        List<ToolActionRules.Rule> active = clientRules;
        return active.isEmpty() ? ToolActionRules.INSTANCE.rules() : active;
    }

    public static void clearClient() {
        clientRules = List.of();
    }
}
