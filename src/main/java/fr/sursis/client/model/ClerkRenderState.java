package fr.sursis.client.model;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ClerkRenderState extends LivingEntityRenderState {
    /** Avancement du coup de tampon, de 0 à 1, ou 0 au repos. */
    public float stampProgress;
}
