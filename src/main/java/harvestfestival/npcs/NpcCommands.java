package harvestfestival.npcs;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf npc summon command for testing and spawning registered NPCs. */
public final class NpcCommands {
    private NpcCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hf")
                .then(Commands.literal("npc")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("summon")
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(NpcCommands::suggestNpcs)
                                        .executes(ctx -> summon(ctx.getSource(), IdentifierArgument.getId(ctx, "id")))))));
    }

    private static CompletableFuture<Suggestions> suggestNpcs(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(NpcRegistry.INSTANCE.ids(), builder);
    }

    private static int summon(CommandSourceStack source, Identifier npcId) {
        if (NpcRegistry.INSTANCE.get(npcId).isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.npc.unknown", npcId.toString()));
            return 0;
        }
        var level = source.getLevel();
        var pos = source.getPosition();
        HfNpcEntity entity = NpcContent.NPC.get().create(level, EntitySpawnReason.COMMAND);
        if (entity == null) {
            source.sendFailure(Component.translatable("commands.harvestfestival.npc.create_failed"));
            return 0;
        }
        entity.setNpcId(npcId.toString());
        entity.setPos(pos.x, pos.y + entity.getNpcRenderOffset(), pos.z);
        if (!HfNpcEntity.isInvulnerableNpc(npcId)) {
            Optional<Town> closestTown = TownSavedData.get(level).findClosest(BlockPos.containing(pos));
            if (closestTown.isPresent() && NpcTownRespawn.isDuplicateInhabitant(
                    npcId,
                    entity.getUUID(),
                    closestTown.get(),
                    uuid -> NpcTownRespawn.isLivingNpcLoaded(level, uuid, npcId))) {
                source.sendFailure(Component.translatable("commands.harvestfestival.npc.duplicate", npcId.toString()));
                return 0;
            }
        }
        level.addFreshEntity(entity);
        entity.tryBindToTown(level);
        source.sendSuccess(() -> Component.translatable("commands.harvestfestival.npc.summoned", npcId.toString()), true);
        return 1;
    }
}
