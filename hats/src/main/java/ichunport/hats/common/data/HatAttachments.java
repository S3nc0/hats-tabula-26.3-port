/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.common.data;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;

/** Fabric data attachments that replace the 1.16 capability and SavedData (ADR-001, "Persistence"). */
public final class HatAttachments
{
    /** The hat a living entity wears. Synced to every client tracking the entity, kept on death and mob conversion. */
    public static final AttachmentType<EntityHat> ENTITY_HAT = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("hats_port", "entity_hat"),
            b -> b.persistent(EntityHat.CODEC).copyOnDeath().syncWith(EntityHat.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** A player's hat inventory. Synced only to that player. */
    public static final AttachmentType<PlayerHats> PLAYER_HATS = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("hats_port", "player_hats"),
            b -> b.persistent(PlayerHats.CODEC).copyOnDeath().syncWith(PlayerHats.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    private HatAttachments() {}

    /** Forces class loading so the types are registered during mod init, before any world loads. */
    public static void init() {}
}
