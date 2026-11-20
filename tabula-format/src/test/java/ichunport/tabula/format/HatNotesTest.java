package ichunport.tabula.format;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HatNotesTest {

    private static TblProject loadFixture(String relativePath) throws Exception {
        Path path = TblRoundTripTest.fixturesRoot().resolve(relativePath);
        TblReadResult.Ok ok = assertInstanceOf(TblReadResult.Ok.class, TblReader.read(path));
        return ok.project();
    }

    @Test
    void parsesAccessoryWithMultipleHideParentPartsAndLayerFromNoLeverHereFixture() throws Exception {
        TblProject project = loadFixture("The Lever/No Lever Here.tbl");
        HatNotes notes = HatNotes.parse(project);

        assertEquals("The Lever", notes.accessoryFor());
        assertEquals(List.of("Top Lever Base", "Top Lever"), notes.hideParentParts());
        assertEquals(List.of("top"), notes.accessoryLayers());
        assertNull(notes.accessoryParent());
        assertNull(notes.rarity());
        assertTrue(notes.unknownNotes().isEmpty());
        assertTrue(notes.warnings().isEmpty());
    }

    @Test
    void parsesMultiLevelAccessoryParentFromDroppingCompanionCubeAndTopHatFixtures() throws Exception {
        TblProject cube = loadFixture("Portal Hat/Looping Portals/Dropping Companion Cube.tbl");
        HatNotes cubeNotes = HatNotes.parse(cube);
        assertEquals("Portal Hat", cubeNotes.accessoryFor());
        assertEquals("Looping Portals", cubeNotes.accessoryParent());
        assertTrue(cubeNotes.unknownNotes().isEmpty());

        TblProject topHat = loadFixture("Pistontop/Top Hat.tbl");
        HatNotes topHatNotes = HatNotes.parse(topHat);
        assertEquals("Pistontop", topHatNotes.accessoryFor());
        assertEquals("Extended Piston", topHatNotes.accessoryParent());
    }

    @Test
    void parsesContributorUuidMiniMeRarityAndPoolFromContributorFixtures() throws Exception {
        TblProject matta = loadFixture("Contributors/(C) TheMattaBase.tbl");
        HatNotes mattaNotes = HatNotes.parse(matta);
        assertEquals(UUID.fromString("44ba40ef-fd8a-446f-834b-5aea42119c92"), mattaNotes.contributorUuid());
        assertTrue(mattaNotes.contributorMiniMe());
        assertEquals("true", mattaNotes.contributorMiniMeRaw());
        assertEquals(HatNotes.Rarity.LEGENDARY, mattaNotes.rarity());
        assertEquals("contributors", mattaNotes.pool());
        assertTrue(mattaNotes.unknownNotes().isEmpty());
        assertTrue(mattaNotes.warnings().isEmpty());

        TblProject creeper = loadFixture("Contributors/(C) creeperdude12321.tbl");
        HatNotes creeperNotes = HatNotes.parse(creeper);
        assertEquals(UUID.fromString("b1478e23-3b73-442e-90fb-998245f895ae"), creeperNotes.contributorUuid());
        assertFalse(creeperNotes.contributorMiniMe());
        assertEquals(HatNotes.Rarity.LEGENDARY, creeperNotes.rarity());
        assertEquals("contributors", creeperNotes.pool());
    }

    @Test
    void preservesAnomalousAndNonHatNotesUntouchedFromPlayerGhostAndBlameTheCommunity() throws Exception {
        TblProject ghost = loadFixture("PlayerGhost.tbl");
        HatNotes ghostNotes = HatNotes.parse(ghost);
        assertEquals(
                List.of("suspected-origin-entity:net.minecraft.entity.player.PlayerEntity"),
                ghostNotes.unknownNotes()
        );
        assertTrue(ghostNotes.warnings().isEmpty());

        TblProject blame = loadFixture("Blame The Community.tbl");
        HatNotes blameNotes = HatNotes.parse(blame);
        assertEquals(List.of("Hats:{\"isMiniMe\":true}"), blameNotes.unknownNotes());
        assertTrue(blameNotes.warnings().isEmpty());
    }

    @Test
    void matches116RulesForCaseTrimmingRepeatsWorthDescriptionAndMiniMeFallbackUuid() {
        List<String> raw = List.of(
                "hats-rarity:  ePiC  ",
                "hats-pool: first_pool ",
                "hats-pool: second_pool ",
                "hats-worth: 150 ",
                "hats-contributor-mini-me: true",
                "hats-accessory: BaseHat ",
                "hats-accessory-layer: top ",
                "hats-accessory-layer: face ",
                "hats-accessory-parent: ParentAcc ",
                "hats-accessory-hide-parent-part: Brim ",
                "hats-accessory-hide-parent-part: Crown ",
                "hats-description:  Just a simple Farmer's Hat: Deluxe Edition  ",
                "custom-note:keep-me"
        );

        HatNotes parsed = HatNotes.parse(raw);
        assertEquals(HatNotes.Rarity.EPIC, parsed.rarity());
        assertEquals("second_pool", parsed.pool(), "Later single-valued key overrides earlier one");
        assertEquals(150, parsed.worth());
        assertTrue(parsed.contributorMiniMe());
        assertEquals(HatNotes.MINI_ME_DEFAULT_UUID, parsed.contributorUuid(),
                "Mini-me without prior UUID assigns EntityHelper.UUID_EXAMPLE fallback");
        assertEquals("BaseHat", parsed.accessoryFor());
        assertEquals(List.of("top", "face"), parsed.accessoryLayers());
        assertEquals("ParentAcc", parsed.accessoryParent());
        assertEquals(List.of("Brim", "Crown"), parsed.hideParentParts());
        assertEquals("Just a simple Farmer's Hat: Deluxe Edition", parsed.description());
        assertEquals(List.of("custom-note:keep-me"), parsed.unknownNotes());
        assertTrue(parsed.warnings().isEmpty());
    }

    @Test
    void recordsWarningsOnInvalidRarityWorthUuidOrUnknownHatPrefixWithoutThrowing() {
        List<String> raw = List.of(
                "hats-rarity:mythic",
                "hats-worth:not_an_int",
                "hats-contributor-uuid:not-a-uuid",
                "hats-unknown-key:foo"
        );

        HatNotes parsed = HatNotes.parse(raw);
        assertNull(parsed.rarity());
        assertNull(parsed.worth());
        assertNull(parsed.contributorUuid());
        assertEquals(List.of("hats-unknown-key:foo"), parsed.unknownNotes());
        assertEquals(4, parsed.warnings().size());
    }

    @Test
    void langKeyNoteIsKeptWithoutAWarning() {
        HatNotes parsed = HatNotes.parse(List.of("hats-rarity:RARE", "hats-lang-key:hats_port.hat.sample"));
        assertEquals(List.of("hats-lang-key:hats_port.hat.sample"), parsed.unknownNotes());
        assertTrue(parsed.warnings().isEmpty(), parsed.warnings().toString());
    }
}
