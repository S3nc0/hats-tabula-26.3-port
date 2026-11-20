package ichunport.tabula.format;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Parser for Hats metadata keys stored in {@link TblProject#notes()}.
 * Matches the exact parsing semantics of {@code HatInfo.findMeta()} in Hats 1.16.
 */
public record HatNotes(
        Rarity rarity,
        String pool,
        Integer worth,
        UUID contributorUuid,
        boolean contributorMiniMe,
        String contributorMiniMeRaw,
        String accessoryFor,
        List<String> accessoryLayers,
        String accessoryParent,
        List<String> hideParentParts,
        String description,
        List<String> unknownNotes,
        List<String> warnings
) {
    /**
     * Fallback contributor UUID assigned in Hats 1.16 ({@code EntityHelper.UUID_EXAMPLE})
     * when {@code hats-contributor-mini-me:} is present without a prior {@code hats-contributor-uuid:}.
     */
    public static final UUID MINI_ME_DEFAULT_UUID = UUID.fromString("deadbeef-dead-beef-dead-deadbeefd00d");

    private static final String KEY_RARITY = "hats-rarity:";
    private static final String KEY_POOL = "hats-pool:";
    private static final String KEY_WORTH = "hats-worth:";
    private static final String KEY_CONTRIBUTOR_UUID = "hats-contributor-uuid:";
    private static final String KEY_CONTRIBUTOR_MINI_ME = "hats-contributor-mini-me:";
    private static final String KEY_ACCESSORY = "hats-accessory:";
    private static final String KEY_ACCESSORY_LAYER = "hats-accessory-layer:";
    private static final String KEY_ACCESSORY_PARENT = "hats-accessory-parent:";
    private static final String KEY_HIDE_PARENT_PART = "hats-accessory-hide-parent-part:";
    private static final String KEY_DESCRIPTION = "hats-description:";
    /** Port addition (HAT_PLAN.md): lang key of the display name. Kept in {@link #unknownNotes()} so it round-trips. */
    public static final String KEY_LANG_KEY = "hats-lang-key:";

    /**
     * Pure-Java representation of Hats rarity tiers (`EnumRarity` in Hats 1.16).
     */
    public enum Rarity {
        COMMON,
        UNCOMMON,
        RARE,
        EPIC,
        LEGENDARY
    }

    public HatNotes {
        Objects.requireNonNull(accessoryLayers, "accessoryLayers");
        Objects.requireNonNull(hideParentParts, "hideParentParts");
        Objects.requireNonNull(unknownNotes, "unknownNotes");
        Objects.requireNonNull(warnings, "warnings");
        accessoryLayers = List.copyOf(accessoryLayers);
        hideParentParts = List.copyOf(hideParentParts);
        unknownNotes = List.copyOf(unknownNotes);
        warnings = List.copyOf(warnings);
    }

    /**
     * Parses hat metadata notes from a {@link TblProject}.
     */
    public static HatNotes parse(TblProject project) {
        Objects.requireNonNull(project, "project");
        return parse(project.notes());
    }

    /**
     * Parses hat metadata notes from a list of raw note strings.
     * Unknown notes are preserved untouched in {@link #unknownNotes()} in their original order.
     */
    public static HatNotes parse(List<String> notes) {
        Objects.requireNonNull(notes, "notes");

        Rarity rarity = null;
        String pool = null;
        Integer worth = null;
        UUID contributorUuid = null;
        boolean contributorMiniMe = false;
        String contributorMiniMeRaw = null;
        String accessoryFor = null;
        List<String> accessoryLayers = new ArrayList<>();
        String accessoryParent = null;
        List<String> hideParentParts = new ArrayList<>();
        String description = null;
        List<String> unknownNotes = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (String note : notes) {
            if (note == null) {
                continue;
            }
            if (note.startsWith(KEY_RARITY)) {
                String val = note.substring(KEY_RARITY.length()).trim().toUpperCase(Locale.ROOT);
                try {
                    rarity = Rarity.valueOf(val);
                } catch (IllegalArgumentException e) {
                    warnings.add("Invalid hats-rarity value: " + note);
                }
            } else if (note.startsWith(KEY_POOL)) {
                pool = note.substring(KEY_POOL.length()).trim();
            } else if (note.startsWith(KEY_WORTH)) {
                String val = note.substring(KEY_WORTH.length()).trim();
                try {
                    worth = Integer.parseInt(val);
                } catch (NumberFormatException e) {
                    warnings.add("Invalid hats-worth integer: " + note);
                }
            } else if (note.startsWith(KEY_CONTRIBUTOR_UUID)) {
                String val = note.substring(KEY_CONTRIBUTOR_UUID.length()).trim();
                try {
                    contributorUuid = UUID.fromString(val);
                } catch (IllegalArgumentException e) {
                    warnings.add("Invalid hats-contributor-uuid value: " + note);
                }
            } else if (note.startsWith(KEY_CONTRIBUTOR_MINI_ME)) {
                contributorMiniMeRaw = note.substring(KEY_CONTRIBUTOR_MINI_ME.length()).trim();
                contributorMiniMe = Boolean.parseBoolean(contributorMiniMeRaw);
                if (contributorUuid == null) {
                    contributorUuid = MINI_ME_DEFAULT_UUID;
                }
            } else if (note.startsWith(KEY_ACCESSORY)) {
                accessoryFor = note.substring(KEY_ACCESSORY.length()).trim();
            } else if (note.startsWith(KEY_ACCESSORY_LAYER)) {
                accessoryLayers.add(note.substring(KEY_ACCESSORY_LAYER.length()).trim());
            } else if (note.startsWith(KEY_ACCESSORY_PARENT)) {
                accessoryParent = note.substring(KEY_ACCESSORY_PARENT.length()).trim();
            } else if (note.startsWith(KEY_HIDE_PARENT_PART)) {
                hideParentParts.add(note.substring(KEY_HIDE_PARENT_PART.length()).trim());
            } else if (note.startsWith(KEY_DESCRIPTION)) {
                description = note.substring(KEY_DESCRIPTION.length()).trim();
            } else {
                unknownNotes.add(note);
                if (note.startsWith("hat") && !note.startsWith(KEY_LANG_KEY)) {
                    warnings.add("Unrecognized hat metadata note: " + note);
                }
            }
        }

        return new HatNotes(
                rarity,
                pool,
                worth,
                contributorUuid,
                contributorMiniMe,
                contributorMiniMeRaw,
                accessoryFor,
                accessoryLayers,
                accessoryParent,
                hideParentParts,
                description,
                unknownNotes,
                warnings
        );
    }
}
