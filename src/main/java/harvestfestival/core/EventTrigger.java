package harvestfestival.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.predicates.ContextAwarePredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** Custom advancement trigger {@code harvestfestival:event} matching a named gameplay event. */
public final class EventTrigger extends SimpleCriterionTrigger<EventTrigger.TriggerInstance> {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "event");

    public static final String FIRST_SHIPPING = "first_shipping";
    public static final String MILLIONAIRE = "millionaire";
    public static final String FIRST_CHRISTMAS = "first_christmas";
    public static final String BIRTHDAY = "birthday";
    public static final String MAKE_FRIEND = "make_friend";
    public static final String CABBAGE = "cabbage";
    public static final String PINEAPPLE = "pineapple";
    public static final String SWEET_POTATO = "sweet_potato";
    public static final String CUCUMBER = "cucumber";
    public static final String TOMATO = "tomato";
    public static final String EGGPLANT = "eggplant";
    public static final String STRAWBERRY = "strawberry";
    public static final String CORN = "corn";
    public static final String GREEN_PEPPER = "green_pepper";

    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, HfCore.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, EventTrigger> TRIGGER =
            TRIGGERS.register("event", EventTrigger::new);

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void triggerEvent(@Nullable ServerPlayer player, @Nullable String eventName) {
        if (player == null || eventName == null || eventName.isBlank()) {
            return;
        }
        this.trigger(player, instance -> instance.matches(eventName));
    }

    public static void trigger(@Nullable ServerPlayer player, @Nullable String eventName) {
        if (player == null || eventName == null || eventName.isBlank()) {
            return;
        }
        TRIGGER.get().triggerEvent(player, eventName);
    }

    public static Criterion<TriggerInstance> criterion(String eventName) {
        return TRIGGER.get().createCriterion(new TriggerInstance(Optional.empty(), eventName));
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, String name)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                Codec.STRING.validate(raw -> raw.isBlank()
                        ? DataResult.error(() -> "Event trigger name cannot be blank")
                        : DataResult.success(raw)).fieldOf("name").forGetter(TriggerInstance::name)
        ).apply(instance, TriggerInstance::new));

        public TriggerInstance {
            player = player == null ? Optional.empty() : player;
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Event trigger name cannot be blank");
            }
        }

        public boolean matches(@Nullable String eventName) {
            return eventName != null && this.name.equals(eventName);
        }
    }
}
