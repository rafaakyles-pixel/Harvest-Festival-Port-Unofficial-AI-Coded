package harvestfestival.animals.client;

import harvestfestival.core.HfCore;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Ported from {@code ModelHarvestCow} (adult and child meshes, 128x128 UV layout). */
public final class HfCowModel extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation ADULT_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "cow"), "adult");
    public static final ModelLayerLocation CHILD_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "cow"), "child");

    private final ModelPart head;
    private final ModelPart earLeft;
    private final ModelPart earRight;
    private final ModelPart snout;
    private final ModelPart neck;
    private final ModelPart hornLeft;
    private final ModelPart hornRight;
    private final ModelPart frontRightLeg;
    private final ModelPart frontLeftLeg;
    private final ModelPart backRightLeg;
    private final ModelPart backLeftLeg;
    private final boolean child;

    public HfCowModel(ModelPart root, boolean child) {
        super(root);
        this.child = child;
        this.head = root.getChild("head");
        this.earLeft = root.getChild("ear_left");
        this.earRight = root.getChild("ear_right");
        this.snout = root.getChild("snout");
        this.neck = root.getChild("neck");
        this.hornLeft = child ? null : root.getChild("horn_left");
        this.hornRight = child ? null : root.getChild("horn_right");
        this.frontRightLeg = root.getChild("front_right_leg");
        this.frontLeftLeg = root.getChild("front_left_leg");
        this.backRightLeg = root.getChild("back_right_leg");
        this.backLeftLeg = root.getChild("back_left_leg");
    }

    public static LayerDefinition createAdultLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(115, 38).addBox(6.5F, -15.5F, -4.5F, 4, 3, 2),
                PartPose.offsetAndRotation(-1.0F, 17.0F, -9.0F, 0.0F, 0.0F, -0.091106186954104F));
        root.addOrReplaceChild("back_right_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -0.5F, 3, 8, 3),
                PartPose.offset(-3.5F, 16.0F, 9.0F));
        root.addOrReplaceChild("front_left_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -1.5F, 3, 8, 3),
                PartPose.offset(3.5F, 16.0F, -4.0F));
        root.addOrReplaceChild("snout",
                CubeListBuilder.create().texOffs(85, 0).addBox(-6.5F, -6.0F, -7.5F, 15, 7, 6),
                PartPose.offset(-1.0F, 17.0F, -9.0F));
        root.addOrReplaceChild("neck",
                CubeListBuilder.create().texOffs(87, 29).addBox(-3.5F, -14.0F, -1.5F, 9, 10, 2),
                PartPose.offset(-1.0F, 17.0F, -9.0F));
        root.addOrReplaceChild("side_left",
                CubeListBuilder.create().texOffs(64, 96).addBox(6.5F, -13.5F, -3.5F, 1, 11, 19),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        root.addOrReplaceChild("udder",
                CubeListBuilder.create().texOffs(0, 45).addBox(-0.5F, 1.0F, 9.0F, 3, 2, 3),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        root.addOrReplaceChild("ear_right",
                CubeListBuilder.create().mirror().texOffs(115, 33).addBox(-8.5F, -15.5F, -6.5F, 4, 3, 2),
                PartPose.offsetAndRotation(-1.0F, 17.0F, -7.0F, 0.0F, 0.0F, 0.091106186954104F));
        root.addOrReplaceChild("front_right_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -1.5F, 3, 8, 3),
                PartPose.offset(-3.5F, 16.0F, -4.0F));
        root.addOrReplaceChild("back_left_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -0.5F, 3, 8, 3),
                PartPose.offset(3.5F, 16.0F, 9.0F));
        root.addOrReplaceChild("horn_right",
                CubeListBuilder.create().mirror().texOffs(117, 27).addBox(-4.0F, -20.0F, -6.5F, 3, 4, 2),
                PartPose.offset(-1.0F, 17.0F, -7.0F));
        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(95, 13).addBox(-4.5F, -16.0F, -5.5F, 11, 10, 4),
                PartPose.offset(-1.0F, 17.0F, -9.0F));
        root.addOrReplaceChild("back_middle",
                CubeListBuilder.create().texOffs(29, 40).addBox(-4.5F, -12.0F, -3.5F, 11, 3, 21),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        root.addOrReplaceChild("back_top",
                CubeListBuilder.create().texOffs(66, 67).addBox(-4.5F, -15.0F, -3.5F, 11, 3, 20),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        root.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(35, 2).addBox(-3.5F, -10.0F, -3.5F, 3, 3, 9),
                PartPose.offsetAndRotation(3.0F, 18.0F, 19.0F, 0.40980330836826856F, 0.0F, 0.0F));
        root.addOrReplaceChild("belly",
                CubeListBuilder.create().texOffs(0, 24).addBox(-1.5F, 0.0F, -1.5F, 5, 1, 13),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        root.addOrReplaceChild("horn_left",
                CubeListBuilder.create().texOffs(117, 27).addBox(2.5F, -20.0F, -4.5F, 3, 4, 2),
                PartPose.offset(-1.0F, 17.0F, -9.0F));
        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 71).addBox(-4.5F, -9.0F, -3.5F, 11, 9, 22),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        root.addOrReplaceChild("side_right",
                CubeListBuilder.create().texOffs(64, 96).addBox(-5.5F, -13.5F, -3.5F, 1, 11, 19),
                PartPose.offset(-1.0F, 17.0F, -5.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition createChildLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("back_middle",
                CubeListBuilder.create().texOffs(47, 25).addBox(-4.5F, -12.0F, -3.5F, 11, 3, 16),
                PartPose.offset(-1.0F, 18.0F, -5.0F));
        root.addOrReplaceChild("neck",
                CubeListBuilder.create().texOffs(87, 29).addBox(-3.5F, -14.0F, -1.5F, 9, 10, 2),
                PartPose.offset(-1.0F, 18.0F, -9.0F));
        root.addOrReplaceChild("side_left",
                CubeListBuilder.create().texOffs(0, 0).addBox(6.5F, -10.5F, -3.5F, 1, 9, 14),
                PartPose.offset(-1.0F, 18.0F, -5.0F));
        root.addOrReplaceChild("front_right_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -1.5F, 3, 7, 3),
                PartPose.offset(-3.5F, 17.0F, -4.0F));
        root.addOrReplaceChild("back_top",
                CubeListBuilder.create().texOffs(80, 50).addBox(-4.5F, -13.0F, -3.5F, 11, 1, 13),
                PartPose.offset(-1.0F, 18.0F, -5.0F));
        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 38).addBox(-4.5F, -9.0F, -3.5F, 11, 9, 17),
                PartPose.offset(-1.0F, 18.0F, -5.0F));
        root.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(35, 2).addBox(-3.5F, -10.0F, -3.5F, 3, 3, 9),
                PartPose.offsetAndRotation(3.0F, 20.0F, 13.0F, 0.40980330836826856F, 0.0F, 0.0F));
        root.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(115, 38).addBox(6.5F, -15.5F, -4.5F, 4, 3, 2),
                PartPose.offsetAndRotation(-1.0F, 18.0F, -9.0F, 0.0F, 0.0F, -0.091106186954104F));
        root.addOrReplaceChild("belly",
                CubeListBuilder.create().texOffs(0, 24).addBox(-1.5F, 0.0F, -1.5F, 5, 1, 13),
                PartPose.offset(-1.0F, 18.0F, -5.0F));
        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(95, 13).addBox(-4.5F, -16.0F, -5.5F, 11, 10, 4),
                PartPose.offset(-1.0F, 18.0F, -9.0F));
        root.addOrReplaceChild("back_left_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -0.5F, 3, 7, 3),
                PartPose.offset(3.5F, 17.0F, 4.0F));
        root.addOrReplaceChild("front_left_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -1.5F, 3, 7, 3),
                PartPose.offset(3.5F, 17.0F, -4.0F));
        root.addOrReplaceChild("ear_right",
                CubeListBuilder.create().mirror().texOffs(115, 33).addBox(-8.5F, -15.5F, -6.5F, 4, 3, 2),
                PartPose.offsetAndRotation(-1.0F, 18.0F, -7.0F, 0.0F, 0.0F, 0.091106186954104F));
        root.addOrReplaceChild("back_right_leg",
                CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, 0.0F, -0.5F, 3, 7, 3),
                PartPose.offset(-3.5F, 17.0F, 4.0F));
        root.addOrReplaceChild("snout",
                CubeListBuilder.create().texOffs(85, 0).addBox(-6.5F, -6.0F, -7.5F, 15, 7, 6),
                PartPose.offset(-1.0F, 18.0F, -9.0F));
        root.addOrReplaceChild("side_right",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.5F, -10.5F, -3.5F, 1, 9, 14),
                PartPose.offset(-1.0F, 18.0F, -5.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float headX = state.xRot * (float) (Math.PI / 360.0);
        float headY = state.yRot * (float) (Math.PI / 720.0);
        this.head.xRot = headX;
        this.head.yRot = headY;
        this.earLeft.xRot = headX;
        this.earLeft.yRot = headY;
        this.earRight.xRot = headX;
        this.earRight.yRot = headY;
        this.snout.xRot = headX;
        this.snout.yRot = headY;
        this.neck.xRot = this.child ? 0.0F : headX;
        this.neck.yRot = headY;
        if (this.hornLeft != null && this.hornRight != null) {
            this.hornLeft.xRot = headX;
            this.hornLeft.yRot = headY;
            this.hornRight.xRot = headX;
            this.hornRight.yRot = headY;
        }
        float pos = state.walkAnimationPos;
        float speed = state.walkAnimationSpeed;
        this.frontRightLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
        this.frontLeftLeg.xRot = Mth.cos(pos * 0.6662F + (float) Math.PI) * 1.4F * speed;
        this.backLeftLeg.xRot = Mth.cos(pos * 0.6662F + (float) Math.PI) * 1.4F * speed;
        this.backRightLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
    }
}
