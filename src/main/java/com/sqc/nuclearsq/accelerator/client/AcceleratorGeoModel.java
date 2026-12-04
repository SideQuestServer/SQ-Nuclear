package com.sqc.nuclearsq.accelerator.client;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.accelerator.AcceleratorSegmentBlockEntity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

public class AcceleratorGeoModel extends GeoModel<AcceleratorSegmentBlockEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "geo/accelerator_segment.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/accelerator_segment.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "animations/accelerator_segment.animation.json");

    @Override
    public ResourceLocation getModelResource(AcceleratorSegmentBlockEntity animatable, @Nullable GeoRenderer<AcceleratorSegmentBlockEntity> renderer) { return MODEL; }

    @Override
    public ResourceLocation getTextureResource(AcceleratorSegmentBlockEntity animatable, @Nullable GeoRenderer<AcceleratorSegmentBlockEntity> renderer) { return TEXTURE; }

    @Deprecated
    @Override
    public ResourceLocation getModelResource(AcceleratorSegmentBlockEntity animatable) { return MODEL; }

    @Deprecated
    @Override
    public ResourceLocation getTextureResource(AcceleratorSegmentBlockEntity animatable) { return TEXTURE; }

    @Override
    public ResourceLocation getAnimationResource(AcceleratorSegmentBlockEntity animatable) { return ANIMATION; }
}
