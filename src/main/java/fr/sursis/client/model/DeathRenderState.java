package fr.sursis.client.model;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class DeathRenderState extends LivingEntityRenderState {
    /** Avancement du coup de faux, de 0 à 1. */
    public float attackAnim;
    /** Avancement de l'incantation (bras levés), de 0 à 1, ou 0 au repos. */
    public float castProgress;
    /** Phase du combat (1 à 3) : les yeux virent au rouge dans la dernière. */
    public int phase = 1;
}
