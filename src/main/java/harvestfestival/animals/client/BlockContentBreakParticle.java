package harvestfestival.animals.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/** Break particle sampling an exact opaque UV sub-region of a block atlas sprite. */
public final class BlockContentBreakParticle extends SingleQuadParticle {
    private final SingleQuadParticle.Layer layer;
    private final float minU;
    private final float maxU;
    private final float minV;
    private final float maxV;
    private final float uo;
    private final float vo;

    public BlockContentBreakParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xa,
            double ya,
            double za,
            TextureAtlasSprite sprite,
            float minU,
            float maxU,
            float minV,
            float maxV) {
        super(level, x, y, z, xa, ya, za, sprite);
        this.minU = minU;
        this.maxU = maxU;
        this.minV = minV;
        this.maxV = maxV;
        this.gravity = 1.0F;
        this.rCol = 0.6F;
        this.gCol = 0.6F;
        this.bCol = 0.6F;
        this.quadSize /= 2.0F;
        this.uo = this.random.nextFloat() * 3.0F;
        this.vo = this.random.nextFloat() * 3.0F;
        this.layer = SingleQuadParticle.Layer.bySprite(this.sprite);
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        return this.layer;
    }

    @Override
    protected float getU0() {
        return this.sprite.getU(this.minU + ((this.uo + 1.0F) / 4.0F) * (this.maxU - this.minU));
    }

    @Override
    protected float getU1() {
        return this.sprite.getU(this.minU + (this.uo / 4.0F) * (this.maxU - this.minU));
    }

    @Override
    protected float getV0() {
        return this.sprite.getV(this.minV + (this.vo / 4.0F) * (this.maxV - this.minV));
    }

    @Override
    protected float getV1() {
        return this.sprite.getV(this.minV + ((this.vo + 1.0F) / 4.0F) * (this.maxV - this.minV));
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final Identifier spriteId;
        private final float minU;
        private final float maxU;
        private final float minV;
        private final float maxV;

        public Provider(Identifier spriteId, float minU, float maxU, float minV, float maxV) {
            this.spriteId = spriteId;
            this.minU = minU;
            this.maxU = maxU;
            this.minV = minV;
            this.maxV = maxV;
        }

        @Override
        public @Nullable Particle createParticle(
                SimpleParticleType options,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xAux,
                double yAux,
                double zAux,
                RandomSource random) {
            TextureAtlasSprite sprite = Minecraft.getInstance()
                    .getAtlasManager()
                    .getAtlasOrThrow(AtlasIds.BLOCKS)
                    .getSprite(this.spriteId);
            return new BlockContentBreakParticle(
                    level, x, y, z, xAux, yAux, zAux, sprite,
                    this.minU, this.maxU, this.minV, this.maxV);
        }
    }
}
