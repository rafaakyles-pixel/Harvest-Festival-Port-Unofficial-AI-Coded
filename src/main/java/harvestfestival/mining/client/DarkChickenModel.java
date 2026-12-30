package harvestfestival.mining.client;

import harvestfestival.core.HfCore;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Isolated MIT chicken/chick meshes (64x32 UV) ported from {@code ModelHarvestChicken} for DarkChicken and DarkChick. */
public final class DarkChickenModel extends EntityModel<DarkChickenRenderState> {
    public static final ModelLayerLocation ADULT_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "dark_chicken"), "adult");
    public static final ModelLayerLocation CHILD_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "dark_chick"), "child");

    private final ModelPart head;
    private final ModelPart beak;
    private final ModelPart crest1;
    private final ModelPart crest2;
    private final ModelPart legRight;
    private final ModelPart legLeft;
    private final ModelPart footRight;
    private final ModelPart footLeft;
    private final ModelPart wingRight;
    private final ModelPart wingLeft;

    public DarkChickenModel(ModelPart root, boolean child) {
        super(root);
        this.head = root.getChild("head");
        this.beak = root.getChild("beak");
        this.crest1 = child ? null : root.getChild("crest1");
        this.crest2 = child ? null : root.getChild("crest2");
        this.legRight = root.getChild("leg_right");
        this.legLeft = root.getChild("leg_left");
        this.footRight = root.getChild("foot_right");
        this.footLeft = root.getChild("foot_left");
        this.wingRight = root.getChild("wing_right");
        this.wingLeft = root.getChild("wing_left");
    }

    public static LayerDefinition createAdultLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("leg_right",
                CubeListBuilder.create().texOffs(0, 20).addBox(-2.0F, 0.0F, -3.0F, 2, 1, 2),
                PartPose.offset(-1.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("crest1",
                CubeListBuilder.create().mirror().texOffs(30, 0).addBox(-2.0F, -7.0F, -2.0F, 2, 2, 6),
                PartPose.offset(1.0F, 13.0F, -4.0F));
        root.addOrReplaceChild("leg_left",
                CubeListBuilder.create().mirror().texOffs(0, 20).addBox(0.0F, 0.0F, -3.0F, 2, 1, 2),
                PartPose.offset(1.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("wing_left",
                CubeListBuilder.create().mirror().texOffs(0, 23).addBox(0.0F, 0.0F, 0.0F, 1, 4, 5),
                PartPose.offsetAndRotation(4.0F, 16.0F, -2.0F, 0.0F, 0.2617994F, 0.0F));
        root.addOrReplaceChild("foot_left",
                CubeListBuilder.create().texOffs(10, 18).addBox(0.0F, 1.0F, -5.0F, 2, 1, 4),
                PartPose.offset(1.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("wing_right",
                CubeListBuilder.create().mirror().texOffs(0, 23).addBox(0.0F, 0.0F, 0.0F, 1, 4, 5),
                PartPose.offsetAndRotation(-4.0F, 16.0F, -2.0F, 0.0F, -0.2617994F, 0.0F));
        root.addOrReplaceChild("foot_right",
                CubeListBuilder.create().texOffs(10, 18).addBox(-2.0F, 1.0F, -5.0F, 2, 1, 4),
                PartPose.offset(-1.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("head",
                CubeListBuilder.create().mirror().texOffs(0, 0).addBox(-5.0F, -5.0F, -4.0F, 8, 8, 8),
                PartPose.offset(1.0F, 13.0F, -4.0F));
        root.addOrReplaceChild("tail",
                CubeListBuilder.create().mirror().texOffs(32, 13).addBox(-3.0F, -3.0F, 7.0F, 4, 3, 2),
                PartPose.offset(1.0F, 19.0F, -1.0F));
        root.addOrReplaceChild("beak",
                CubeListBuilder.create().mirror().texOffs(13, 28).addBox(-2.0F, -1.0F, -6.0F, 2, 2, 2),
                PartPose.offset(1.0F, 13.0F, -4.0F));
        root.addOrReplaceChild("breast",
                CubeListBuilder.create().mirror().texOffs(22, 18).addBox(-4.0F, -3.0F, -6.0F, 6, 5, 2),
                PartPose.offset(1.0F, 19.0F, -1.0F));
        root.addOrReplaceChild("butt",
                CubeListBuilder.create().mirror().texOffs(44, 8).addBox(-4.0F, -3.0F, 3.0F, 6, 5, 4),
                PartPose.offset(1.0F, 19.0F, -1.0F));
        root.addOrReplaceChild("crest2",
                CubeListBuilder.create().mirror().texOffs(21, 25).addBox(-2.0F, -6.0F, 4.0F, 2, 5, 2),
                PartPose.offset(1.0F, 13.0F, -4.0F));
        root.addOrReplaceChild("back",
                CubeListBuilder.create().mirror().texOffs(46, 0).addBox(-3.0F, -5.0F, 1.0F, 4, 2, 5),
                PartPose.offset(1.0F, 19.0F, -1.0F));
        root.addOrReplaceChild("chest",
                CubeListBuilder.create().mirror().texOffs(34, 19).addBox(-5.0F, -3.0F, -4.0F, 8, 6, 7),
                PartPose.offset(1.0F, 19.0F, -1.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition createChildLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("leg_right",
                CubeListBuilder.create().mirror().texOffs(0, 20).addBox(-2.0F, 0.0F, -3.0F, 1, 1, 1),
                PartPose.offset(0.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("leg_left",
                CubeListBuilder.create().mirror().texOffs(0, 20).addBox(0.0F, 0.0F, -3.0F, 1, 1, 1),
                PartPose.offset(1.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("wing_left",
                CubeListBuilder.create().mirror().texOffs(0, 23).addBox(0.0F, 0.0F, 0.0F, 1, 2, 3),
                PartPose.offsetAndRotation(2.0F, 19.0F, -1.0F, 0.0F, 0.2617994F, 0.0F));
        root.addOrReplaceChild("foot_left",
                CubeListBuilder.create().mirror().texOffs(10, 18).addBox(0.0F, 1.0F, -4.0F, 1, 1, 2),
                PartPose.offset(1.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("wing_right",
                CubeListBuilder.create().mirror().texOffs(0, 23).addBox(0.0F, 0.0F, 0.0F, 1, 2, 3),
                PartPose.offsetAndRotation(-3.0F, 19.0F, -2.0F, 0.0F, -0.2617994F, 0.0F));
        root.addOrReplaceChild("foot_right",
                CubeListBuilder.create().mirror().texOffs(10, 18).addBox(-2.0F, 1.0F, -4.0F, 1, 1, 2),
                PartPose.offset(0.0F, 22.0F, 2.0F));
        root.addOrReplaceChild("tail",
                CubeListBuilder.create().mirror().texOffs(0, 29).addBox(0.0F, 0.0F, 0.0F, 0, 0, 0),
                PartPose.offset(0.0F, 21.0F, -2.0F));
        root.addOrReplaceChild("beak",
                CubeListBuilder.create().mirror().texOffs(13, 28).addBox(-0.5F, -3.0F, -3.0F, 1, 1, 1),
                PartPose.offset(0.0F, 20.0F, -2.0F));
        root.addOrReplaceChild("chest",
                CubeListBuilder.create().mirror().texOffs(0, 8).addBox(-2.0F, -2.0F, -1.0F, 4, 3, 5),
                PartPose.offset(0.0F, 21.0F, -2.0F));
        root.addOrReplaceChild("head",
                CubeListBuilder.create().mirror().texOffs(0, 0).addBox(-2.0F, -5.0F, -2.0F, 4, 4, 4),
                PartPose.offset(0.0F, 20.0F, -2.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(DarkChickenRenderState state) {
        super.setupAnim(state);
        float headX = state.xRot * 0.017453292F;
        float headY = state.yRot * 0.017453292F;
        this.head.xRot = headX;
        this.head.yRot = headY;
        this.beak.xRot = headX;
        this.beak.yRot = headY;
        if (this.crest1 != null && this.crest2 != null) {
            this.crest1.xRot = headX;
            this.crest1.yRot = headY;
            this.crest2.xRot = headX;
            this.crest2.yRot = headY;
        }
        float pos = state.walkAnimationPos;
        float speed = state.walkAnimationSpeed;
        float rightLegAngle = Mth.cos(pos * 0.6662F) * 1.4F * speed;
        float leftLegAngle = Mth.cos(pos * 0.6662F + (float) Math.PI) * 1.4F * speed;
        this.legRight.xRot = rightLegAngle;
        this.footRight.xRot = rightLegAngle;
        this.legLeft.xRot = leftLegAngle;
        this.footLeft.xRot = leftLegAngle;
        float flapAngle = (Mth.sin(state.flap) + 1.0F) * state.flapSpeed;
        this.wingRight.zRot = flapAngle;
        this.wingLeft.zRot = -flapAngle;
    }
}
