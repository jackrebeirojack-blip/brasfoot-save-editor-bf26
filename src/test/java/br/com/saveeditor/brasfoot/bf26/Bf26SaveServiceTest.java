package br.com.saveeditor.brasfoot.bf26;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Bf26SaveServiceTest {

    private final Bf26SaveService service = new Bf26SaveService();

    @Test
    void opensBf26SaveAndWritesCopyWithoutTouchingSource(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSave());
        byte[] original = Files.readAllBytes(source);

        assertTrue(service.isBf26Save(source));
        Bf26SaveService.Bf26Save save = service.open(source);
        assertEquals(2026, save.summary().currentYear());
        assertEquals("MARLOS", save.summary().coachName());
        assertEquals(10_000_000.0, save.summary().money());
        assertEquals(1, save.summary().teamCount());
        assertEquals(1, save.summary().playerCount());
        assertEquals("Praia Grande", save.summary().teams().get(0).name());
        assertEquals("ATA", save.summary().teams().get(0).squad().get(0).position());
        assertEquals(90, save.summary().teams().get(0).squad().get(0).overall());

        assertThrows(IllegalArgumentException.class, () -> service.writeCopy(save, source));

        service.setMoney(save, 11_000_000.0);
        Path copy = service.writeCopy(save, dir.resolve("copia.sav"));
        assertEquals(11_000_000.0, service.open(copy).summary().money());
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(source)));
    }

    @Test
    void editsTeamMoneyAndPlayerOverallAndAge(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSave());
        Bf26SaveService.Bf26Save save = service.open(source);

        assertEquals(1, service.teams(save).size());
        assertEquals(0, service.teams(save).get(0).index());
        assertEquals("praiagrande_bra", service.teams(save).get(0).fileRef());
        assertEquals(5_000_000.0, service.teams(save).get(0).money());
        assertEquals(1, service.teams(save).get(0).squadSize());
        assertEquals(0, service.playerTeamIndex(save));
        assertEquals("MAGAIVER", service.squad(save, 0).get(0).name());
        assertEquals(90, service.squad(save, 0).get(0).overall());
        assertEquals(16, service.squad(save, 0).get(0).age());

        service.setTeamMoney(save, 0, 7_500_000.0);
        service.setPlayerOverall(save, 0, 0, 99);
        service.setPlayerAge(save, 0, 0, 21);

        Path copy = service.writeCopy(save, dir.resolve("editado.sav"));
        Bf26SaveService.Bf26Save reread = service.open(copy);
        assertEquals(7_500_000.0, service.teams(reread).get(0).money());
        assertEquals(99, service.squad(reread, 0).get(0).overall());
        assertEquals(21, service.squad(reread, 0).get(0).age());
        assertEquals(10_000_000.0, reread.summary().money());
    }

    @Test
    void rejectsOutOfRangeEdits(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSave());
        Bf26SaveService.Bf26Save save = service.open(source);

        assertThrows(IllegalArgumentException.class, () -> service.setPlayerOverall(save, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> service.setPlayerOverall(save, 0, 0, 100));
        assertThrows(IllegalArgumentException.class, () -> service.setPlayerAge(save, 0, 0, 13));
        assertThrows(IllegalArgumentException.class, () -> service.setPlayerAge(save, 0, 0, 61));
        assertThrows(IllegalArgumentException.class, () -> service.setTeamMoney(save, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> service.setMoney(save, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> service.setTeamMoney(save, 9, 1));
        assertThrows(IllegalArgumentException.class, () -> service.setPlayerAge(save, 0, 9, 20));
        // Nada mudou depois das recusas.
        assertEquals(90, service.squad(save, 0).get(0).overall());
        assertEquals(5_000_000.0, service.teams(save).get(0).money());
    }

    @Test
    void searchForceBuyPresetsAndBatch(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSaveTwoTeams());
        Bf26SaveService.Bf26Save save = service.open(source);
        int mine = service.playerTeamIndex(save);
        assertEquals(0, mine);
        assertEquals(2, service.teams(save).size());

        // Busca com filtros combinados, nome por pedaco sem acento.
        var found = service.searchPlayers(save, "vitinha", "M", 20, 30, 60, false);
        assertEquals(1, found.size());
        assertEquals("Vitinha Teste", found.get(0).name());
        assertEquals("PSG", found.get(0).teamName());
        assertEquals(65, found.get(0).overall());
        assertTrue(found.get(0).injured());
        assertEquals(3, found.get(0).suspensionGames());
        assertEquals(0, service.searchPlayers(save, "vitinha", "M", 20, 30, 60, true).size());
        assertEquals(1, service.searchPlayers(save, "", "Todas", 0, 99, 0, true).size());
        assertEquals(0, service.searchPlayers(save, "", "G", 0, 99, 0, false).size());

        // Comprar forcado sem descontar dinheiro.
        int rival = found.get(0).teamIndex();
        var result = service.forceBuy(save, rival, found.get(0).playerIndex());
        assertEquals("Vitinha Teste", result.playerName());
        assertEquals("PSG", result.fromTeamName());
        assertEquals("Praia Grande", result.toTeamName());
        assertEquals(1, result.fromSquadSize());
        assertEquals(2, result.toSquadSize());
        assertEquals(10_000_000.0, service.refreshSummary(save).money());
        assertEquals(5_000_000.0, service.teams(save).get(mine).money());
        assertThrows(IllegalArgumentException.class, () -> service.forceBuy(save, mine, 0));
        // Capitao do time de origem foi limpo.
        Object rivalTeam = ((List<?>) get(save.root(), "teams")).get(rival);
        assertEquals(null, get(rivalTeam, "captainName"));

        // Presets no jogador comprado (agora indice 1 do meu elenco).
        service.presetMaxOverall(save, mine, 1);
        assertTrue(service.healPlayer(save, mine, 1));
        assertTrue(service.clearSuspension(save, mine, 1));
        var bought = service.squad(save, mine).get(1);
        assertEquals(99, bought.overall());
        assertFalse(bought.injured());
        assertEquals(0, bought.suspensionGames());
        assertFalse(service.healPlayer(save, mine, 1));

        // Lote no elenco.
        assertEquals(2, service.setSquadOverall(save, mine, 80));
        assertEquals(2, service.setSquadAge(save, mine, 20));
        assertEquals(0, service.healSquad(save, mine));
        assertEquals(0, service.clearSquadSuspension(save, mine));
        assertThrows(IllegalArgumentException.class, () -> service.setSquadOverall(save, mine, 100));
        assertThrows(IllegalArgumentException.class, () -> service.setSquadAge(save, mine, 13));

        Path copy = service.writeCopy(save, dir.resolve("trapaceador.sav"));
        Bf26SaveService.Bf26Save reread = service.open(copy);
        assertEquals(2, service.squad(reread, mine).size());
        assertEquals(1, service.squad(reread, rival).size());
        assertEquals("Vitinha Teste", service.squad(reread, mine).get(1).name());
        assertEquals(80, service.squad(reread, mine).get(0).overall());
        assertEquals(80, service.squad(reread, mine).get(1).overall());
        assertEquals(20, service.squad(reread, mine).get(1).age());
        assertFalse(service.squad(reread, mine).get(1).injured());
        assertEquals(10_000_000.0, reread.summary().money());
    }


    @Test
    void transferPlayerToAnyTeamWithoutTouchingMoney(@TempDir Path dir) throws Exception {
        Path source = dir.resolve("carreira.sav");
        Files.write(source, gzipSaveThreeTeams());
        byte[] original = Files.readAllBytes(source);
        Bf26SaveService.Bf26Save save = service.open(source);
        int mine = service.playerTeamIndex(save);
        assertEquals(0, mine);
        assertEquals(3, service.teams(save).size());

        // Destino igual a origem: recusa sem alterar nada.
        assertThrows(IllegalArgumentException.class,
                () -> service.transferPlayer(save, 1, 0, 1));
        assertEquals(2, service.squad(save, 1).size());
        // Destino inexistente: recusa sem alterar nada.
        assertThrows(IllegalArgumentException.class,
                () -> service.transferPlayer(save, 1, 0, 99));
        assertEquals(2, service.squad(save, 1).size());

        // Vitinha: PSG (1) -> Real Teste (2), terceiro time, sem descontar.
        var result = service.transferPlayer(save, 1, 0, 2);
        assertEquals("Vitinha Teste", result.playerName());
        assertEquals("PSG", result.fromTeamName());
        assertEquals("Real Teste", result.toTeamName());
        assertEquals(1, result.fromSquadSize());
        assertEquals(2, result.toSquadSize());
        assertEquals(10_000_000.0, service.refreshSummary(save).money());
        assertEquals(5_000_000.0, service.teams(save).get(0).money());
        assertEquals(900_000_000.0, service.teams(save).get(1).money());
        assertEquals(700_000_000.0, service.teams(save).get(2).money());
        assertEquals(1, service.squad(save, mine).size());

        // Limpeza igual a do comprar forcado.
        Object psg = ((List<?>) get(save.root(), "teams")).get(1);
        assertEquals(null, get(psg, "captainName"));
        Object moved = ((List<?>) get(((List<?>) get(save.root(), "teams")).get(2), "squad")).get(1);
        assertEquals("Vitinha Teste", get(moved, "nome"));
        assertEquals(false, get(moved, "loaned"));
        assertEquals(null, get(moved, "loanedFromTeam"));
        assertEquals(false, get(moved, "transferListed"));
        assertEquals(false, get(moved, "listedForLoan"));
        assertEquals(false, get(moved, "titular"));
        assertEquals(-1, get(moved, "fieldPositionIndex"));
        assertEquals(-1, get(moved, "benchPositionIndex"));

        Path copy = service.writeCopy(save, dir.resolve("transferido.sav"));
        Bf26SaveService.Bf26Save reread = service.open(copy);
        assertEquals(1, service.squad(reread, 1).size());
        assertEquals(2, service.squad(reread, 2).size());
        assertEquals("Vitinha Teste", service.squad(reread, 2).get(1).name());
        assertEquals(10_000_000.0, reread.summary().money());
        assertEquals(700_000_000.0, service.teams(reread).get(2).money());
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(source)));
    }

    @Test
    void recognizesBf26GameByExeFolderParentFolderAndZip(@TempDir Path dir) throws Exception {
        Path gameDir = Files.createDirectories(dir.resolve("BF26"));
        Path exe = Files.createFile(gameDir.resolve("brasfoot26.exe"));
        assertTrue(service.isBf26GamePackage(exe));
        assertTrue(service.isBf26GamePackage(gameDir));
        assertTrue(service.isBf26GamePackage(dir));
        assertEquals(gameDir, service.bf26InstallationDirectory(dir));
        assertEquals(gameDir, service.bf26InstallationDirectory(exe));

        Path renamed = dir.resolve("jogo-renomeado.exe");
        Files.writeString(renamed, "MZ GameData PlayerInfo FinanceManager serialization-config");
        assertTrue(service.isBf26GamePackage(renamed));

        Path zip = dir.resolve("BF26.zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            out.putNextEntry(new ZipEntry("BF26/META-INF/native-image/serialization-config.json"));
            out.write("{\"types\":[{\"name\":\"GameData\"},{\"name\":\"Team\"},"
                    .concat("{\"name\":\"Player\"},{\"name\":\"Coach\"}]}")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.closeEntry();
        }
        assertTrue(service.isBf26GamePackage(zip));

        Path configOnly = Files.createDirectories(dir.resolve("so-config"));
        Path config = Files.createDirectories(configOnly.resolve("META-INF").resolve("native-image"))
                .resolve("serialization-config.json");
        Files.writeString(config, "\"GameData\" \"Team\" \"Player\" \"Coach\"");
        assertTrue(service.isBf26GamePackage(configOnly));

        Path otherExe = dir.resolve("outro.exe");
        Files.writeString(otherExe, "programa qualquer");
        assertFalse(service.isBf26GamePackage(otherExe));
        assertFalse(service.isBf26GamePackage(dir.resolve("nao-existe.exe")));
        assertFalse(service.isBf26GamePackage(null));
    }

    @Test
    void rejectsNonBf26File(@TempDir Path dir) throws Exception {
        Path other = dir.resolve("outro.sav");
        Files.writeString(other, "nao e save");
        assertFalse(service.isBf26Save(other));
        assertThrows(IllegalArgumentException.class, () -> service.open(other));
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
        set(team, "squad", new java.util.ArrayList<>(List.of(player)));

        Object root = newMirror("GameData");
        set(root, "currentYear", 2026);
        set(root, "coachName", "MARLOS");
        set(root, "playerTeam", "praiagrande_bra");
        set(root, "money", 10_000_000.0);
        set(root, "teams", new java.util.ArrayList<>(List.of(team)));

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
        set(rival1, "injurySeverity", 1);
        set(rival1, "injuryReturnDate", "26/01/2026");
        set(rival1, "suspensionGames", 3);
        set(rival1, "yellowCardCount", 2);
        set(rival1, "expelled", true);
        set(rival1, "transferListed", true);
        set(rival1, "titular", true);

        Object rival2 = newMirror("PlayerInfo");
        set(rival2, "nome", "Outro Jogador");
        set(rival2, "posicao", "Z");
        set(rival2, "overall", 50);
        set(rival2, "idade", 30);

        Object team = newMirror("Team");
        set(team, "nome", "Praia Grande");
        set(team, "fileRef", "praiagrande_bra");
        set(team, "money", 5_000_000.0);
        set(team, "userControlled", true);
        set(team, "squad", new java.util.ArrayList<>(List.of(mine1)));

        Object rival = newMirror("Team");
        set(rival, "nome", "PSG");
        set(rival, "fileRef", "parissaintgermain_fr");
        set(rival, "money", 900_000_000.0);
        set(rival, "captainName", "Vitinha Teste");
        set(rival, "squad", new java.util.ArrayList<>(List.of(rival1, rival2)));

        Object root = newMirror("GameData");
        set(root, "currentYear", 2026);
        set(root, "coachName", "MARLOS");
        set(root, "playerTeam", "praiagrande_bra");
        set(root, "money", 10_000_000.0);
        set(root, "teams", new java.util.ArrayList<>(List.of(team, rival)));

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer);
             ObjectOutputStream out = new ObjectOutputStream(gzip)) {
            out.writeObject(root);
        }
        return buffer.toByteArray();
    }


    private byte[] gzipSaveThreeTeams() throws Exception {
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
        set(rival1, "loaned", true);
        set(rival1, "loanedFromTeam", "outro_time");
        set(rival1, "transferListed", true);
        set(rival1, "listedForLoan", true);
        set(rival1, "titular", true);
        set(rival1, "fieldPositionIndex", 5);
        set(rival1, "benchPositionIndex", 2);

        Object rival2 = newMirror("PlayerInfo");
        set(rival2, "nome", "Outro Jogador");
        set(rival2, "posicao", "Z");
        set(rival2, "overall", 50);
        set(rival2, "idade", 30);

        Object third1 = newMirror("PlayerInfo");
        set(third1, "nome", "Jogador do Real");
        set(third1, "posicao", "A");
        set(third1, "overall", 70);
        set(third1, "idade", 24);

        Object team = newMirror("Team");
        set(team, "nome", "Praia Grande");
        set(team, "fileRef", "praiagrande_bra");
        set(team, "money", 5_000_000.0);
        set(team, "userControlled", true);
        set(team, "squad", new java.util.ArrayList<>(List.of(mine1)));

        Object rival = newMirror("Team");
        set(rival, "nome", "PSG");
        set(rival, "fileRef", "parissaintgermain_fr");
        set(rival, "money", 900_000_000.0);
        set(rival, "captainName", "Vitinha Teste");
        set(rival, "squad", new java.util.ArrayList<>(List.of(rival1, rival2)));

        Object third = newMirror("Team");
        set(third, "nome", "Real Teste");
        set(third, "fileRef", "realteste_es");
        set(third, "money", 700_000_000.0);
        set(third, "squad", new java.util.ArrayList<>(List.of(third1)));

        Object root = newMirror("GameData");
        set(root, "currentYear", 2026);
        set(root, "coachName", "MARLOS");
        set(root, "playerTeam", "praiagrande_bra");
        set(root, "money", 10_000_000.0);
        set(root, "teams", new java.util.ArrayList<>(List.of(team, rival, third)));

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer);
             ObjectOutputStream out = new ObjectOutputStream(gzip)) {
            out.writeObject(root);
        }
        return buffer.toByteArray();
    }

    private Object get(Object target, String field) throws Exception {
        return target.getClass().getField(field).get(target);
    }
}
