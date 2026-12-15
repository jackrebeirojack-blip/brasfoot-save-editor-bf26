package br.com.saveeditor.brasfoot.infrastructure.adapters.in.swing;

import br.com.saveeditor.brasfoot.bf26.Bf26SaveService;
import br.com.saveeditor.brasfoot.presentation.presenter.BrasfootPresenter;
import br.com.saveeditor.brasfoot.presentation.view.BrasfootDesktopView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class Bf26EditorPanelTest {

    @Test
    void editsAndSavesCopyRefusingOriginal(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSave());
        byte[] original = Files.readAllBytes(source);

        Bf26SaveService service = new Bf26SaveService();
        BrasfootPresenter presenter = new BrasfootPresenter(null, null, null, null, null,
                null, null, null, service);
        presenter.attach(mock(BrasfootDesktopView.class));
        presenter.openSave(source);

        List<String> statuses = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Path copy = dir.resolve("carreira-editado.sav");
        SwingUtilities.invokeAndWait(() -> {
            Bf26EditorPanel panel = new Bf26EditorPanel(presenter, statuses::add,
                    (title, message) -> errors.add(title + ": " + message));
            panel.showSave(presenter.bf26Summary(), source);

            assertTrue(panel.summaryText().contains("2026"), panel.summaryText());
            assertTrue(panel.summaryText().contains("MARLOS"), panel.summaryText());
            assertEquals(1, panel.visibleTeamCount());
            assertEquals("Praia Grande", panel.selectedTeam().name());
            assertEquals(1, panel.visibleSquadCount());
            assertEquals("MAGAIVER", panel.selectedPlayer().name());

            panel.setTeamSearchText("praia");
            assertEquals(1, panel.visibleTeamCount());
            panel.setTeamSearchText("inexistente");
            assertEquals(0, panel.visibleTeamCount());
            panel.setTeamSearchText("");
            panel.selectTeam(0);
            panel.selectPlayer(0);

            panel.setRootMoneyText("12000000");
            panel.clickApplyRootMoney();
            panel.setTeamMoneyText("7500000");
            panel.clickApplyTeamMoney();
            panel.selectPlayer(0);
            panel.setOverallValue(99);
            panel.setAgeValue(21);
            panel.clickApplyPlayer();
            assertEquals(99, panel.selectedPlayer().overall());
            assertEquals(21, panel.selectedPlayer().age());

            assertNull(panel.saveCopyTo(source));
            assertEquals(1, errors.size());
            assertEquals(copy, panel.saveCopyTo(copy));
        });

        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(source)));
        Bf26SaveService.Bf26Save reread = service.open(copy);
        assertEquals(12_000_000.0, reread.summary().money());
        assertEquals(7_500_000.0, service.teams(reread).get(0).money());
        assertEquals(99, service.squad(reread, 0).get(0).overall());
        assertEquals(21, service.squad(reread, 0).get(0).age());
        assertEquals("carreira-editado.sav", Bf26EditorPanel.suggestedCopyName(source));
    }

    @Test
    void trapaceadorSearchBuyPresetAndBatch(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSaveTwoTeams());
        byte[] original = Files.readAllBytes(source);

        Bf26SaveService service = new Bf26SaveService();
        BrasfootPresenter presenter = new BrasfootPresenter(null, null, null, null, null,
                null, null, null, service);
        presenter.attach(mock(BrasfootDesktopView.class));
        presenter.openSave(source);

        List<String> statuses = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Path copy = dir.resolve("carreira-trapaceador.sav");
        SwingUtilities.invokeAndWait(() -> {
            Bf26EditorPanel panel = new Bf26EditorPanel(presenter, statuses::add,
                    (title, message) -> errors.add(title + ": " + message));
            panel.showSave(presenter.bf26Summary(), source);
            assertEquals("Praia Grande", panel.selectedTeam().name());
            assertEquals(1, panel.visibleSquadCount());

            panel.setPlayerSearchName("vitinha");
            panel.setPlayerSearchPosition("M");
            panel.setMinOverall(60);
            panel.clickSearchPlayers();
            assertEquals(1, panel.searchResultCount());
            assertEquals(1, panel.visibleSearchCount());
            panel.selectSearchResult(0);
            assertEquals("Vitinha Teste", panel.selectedPlayer().name());

            panel.clickForceBuy();
            assertEquals("Praia Grande", panel.selectedTeam().name());
            assertEquals(2, panel.visibleSquadCount());

            panel.selectPlayer(1);
            panel.clickPresetMax();
            panel.clickHeal();
            panel.clickClearSuspension();
            assertEquals(99, panel.selectedPlayer().overall());
            assertEquals(false, panel.selectedPlayer().injured());
            assertEquals(0, panel.selectedPlayer().suspensionGames());

            panel.setOverallValue(80);
            panel.clickBatchOverall();
            panel.setAgeValue(20);
            panel.clickBatchAge();
            panel.clickBatchHeal();
            panel.clickBatchSuspension();
            assertEquals(80, panel.selectedPlayer().overall());
            assertEquals(20, panel.selectedPlayer().age());

            assertEquals(copy, panel.saveCopyTo(copy));
            assertTrue(errors.isEmpty(), errors.toString());
        });

        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(source)));
        Bf26SaveService.Bf26Save reread = service.open(copy);
        int mine = service.playerTeamIndex(reread);
        assertEquals(2, service.squad(reread, mine).size());
        assertEquals("Vitinha Teste", service.squad(reread, mine).get(1).name());
        assertEquals(80, service.squad(reread, mine).get(1).overall());
        assertEquals(10_000_000.0, reread.summary().money());
    }


    @Test
    void transferPlayerToAnyTeamWithFilterAndRefusal(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSaveTwoTeams());
        byte[] original = Files.readAllBytes(source);

        Bf26SaveService service = new Bf26SaveService();
        BrasfootPresenter presenter = new BrasfootPresenter(null, null, null, null, null,
                null, null, null, service);
        presenter.attach(mock(BrasfootDesktopView.class));
        presenter.openSave(source);

        List<String> statuses = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Path copy = dir.resolve("carreira-transferido.sav");
        SwingUtilities.invokeAndWait(() -> {
            Bf26EditorPanel panel = new Bf26EditorPanel(presenter, statuses::add,
                    (title, message) -> errors.add(title + ": " + message));
            panel.showSave(presenter.bf26Summary(), source);
            assertEquals("Praia Grande", panel.selectedTeam().name());
            panel.selectPlayer(0);
            assertEquals("MAGAIVER", panel.selectedPlayer().name());

            // Seletor com todos os times, filtrável por nome.
            assertEquals(2, panel.transferDestinationCount());
            panel.setTransferSearchText("psg");
            assertEquals(1, panel.transferDestinationCount());
            panel.setTransferSearchText("");
            assertEquals(2, panel.transferDestinationCount());

            // Destino igual a origem: aviso e nada muda.
            panel.selectTransferDestination(0);
            assertTrue(panel.transferInfoText().contains("Praia Grande -> Praia Grande"),
                    panel.transferInfoText());
            panel.clickTransfer();
            assertEquals(1, errors.size());
            assertTrue(errors.get(0).contains("Transferir"), errors.toString());
            assertEquals(1, panel.visibleSquadCount());

            // Transferir p/ o PSG (não é o meu time), sem descontar.
            panel.selectTransferDestination(1);
            assertTrue(panel.transferInfoText().contains("MAGAIVER: Praia Grande -> PSG"),
                    panel.transferInfoText());
            panel.clickTransfer();
            assertEquals("PSG", panel.selectedTeam().name());
            assertEquals(2, panel.visibleSquadCount());
            assertTrue(statuses.stream().anyMatch(
                    text -> text.contains("Praia Grande -> PSG")), statuses.toString());

            assertEquals(copy, panel.saveCopyTo(copy));
        });

        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(source)));
        Bf26SaveService.Bf26Save reread = service.open(copy);
        assertEquals(0, service.squad(reread, 0).size());
        assertEquals(2, service.squad(reread, 1).size());
        assertEquals("MAGAIVER", service.squad(reread, 1).get(1).name());
        assertEquals(10_000_000.0, reread.summary().money());
        assertEquals(5_000_000.0, service.teams(reread).get(0).money());
        assertEquals(900_000_000.0, service.teams(reread).get(1).money());
    }

    private byte[] gzipSave() throws Exception {
        Object player = newMirror("PlayerInfo");
        set(player, "nome", "MAGAIVER");
        set(player, "posicao", "ATA");
        set(player, "overall", 90);
        set(player, "idade", 16);

        Object team = newMirror("Team");
        set(team, "nome", "Praia Grande");
        set(team, "fileRef", "praiagrande_bra");
        set(team, "money", 5_000_000.0);
        set(team, "userControlled", true);
        set(team, "squad", new ArrayList<>(List.of(player)));

        Object root = newMirror("GameData");
        set(root, "currentYear", 2026);
        set(root, "coachName", "MARLOS");
        set(root, "playerTeam", "praiagrande_bra");
        set(root, "money", 10_000_000.0);
        set(root, "teams", new ArrayList<>(List.of(team)));

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer);
             ObjectOutputStream out = new ObjectOutputStream(gzip)) {
            out.writeObject(root);
        }
        return buffer.toByteArray();
    }

    private Object newMirror(String className) throws Exception {
        return Class.forName(className).getDeclaredConstructor().newInstance();
    }

    private void set(Object target, String field, Object value) throws Exception {
        target.getClass().getField(field).set(target, value);
    }

    private byte[] gzipSaveTwoTeams() throws Exception {
        Object mine1 = newMirror("PlayerInfo");
        set(mine1, "nome", "MAGAIVER");
        set(mine1, "posicao", "A");
        set(mine1, "overall", 90);
        set(mine1, "idade", 16);

        Object rival1 = newMirror("PlayerInfo");
        set(rival1, "nome", "Vitinha Teste");
        set(rival1, "posicao", "M");
        set(rival1, "overall", 65);
        set(rival1, "idade", 26);
        set(rival1, "injured", true);
        set(rival1, "injuryGames", 2);
        set(rival1, "suspensionGames", 3);
        set(rival1, "yellowCardCount", 2);

        Object team = newMirror("Team");
        set(team, "nome", "Praia Grande");
        set(team, "fileRef", "praiagrande_bra");
        set(team, "money", 5_000_000.0);
        set(team, "userControlled", true);
        set(team, "squad", new ArrayList<>(List.of(mine1)));

        Object rival = newMirror("Team");
        set(rival, "nome", "PSG");
        set(rival, "fileRef", "parissaintgermain_fr");
        set(rival, "money", 900_000_000.0);
        set(rival, "squad", new ArrayList<>(List.of(rival1)));

        Object root = newMirror("GameData");
        set(root, "currentYear", 2026);
        set(root, "coachName", "MARLOS");
        set(root, "playerTeam", "praiagrande_bra");
        set(root, "money", 10_000_000.0);
        set(root, "teams", new ArrayList<>(List.of(team, rival)));

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer);
             ObjectOutputStream out = new ObjectOutputStream(gzip)) {
            out.writeObject(root);
        }
        return buffer.toByteArray();
    }
}
