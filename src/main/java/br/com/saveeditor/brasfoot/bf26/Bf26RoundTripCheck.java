package br.com.saveeditor.brasfoot.bf26;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Verificação manual de ida e volta do save BF26, sempre em cópias:
 * abre, resume, grava cópia sem alterar, reabre e confere; depois altera
 * o dinheiro numa segunda cópia e confere a releitura.
 *
 * <p>Uso: {@code Bf26RoundTripCheck <save.sav> <diretorio-de-saida>}
 */
public final class Bf26RoundTripCheck {

    private Bf26RoundTripCheck() {
    }

    public static void main(String[] args) throws Exception {
        Path source = Path.of(args[0]);
        Path outDir = Path.of(args[1]);
        Files.createDirectories(outDir);
        Bf26SaveService service = new Bf26SaveService();

        System.out.println("origem=" + source + " bytes=" + Files.size(source)
                + " md5=" + md5(source));
        System.out.println("reconhece_bf26=" + service.isBf26Save(source));

        Bf26SaveService.Bf26Save save = service.open(source);
        printSummary("leitura", save.summary());

        Path copy = outDir.resolve("copia-sem-alterar.sav");
        service.writeCopy(save, copy);
        System.out.println("copia=" + copy + " bytes=" + Files.size(copy) + " md5=" + md5(copy));

        Bf26SaveSummary reread = service.open(copy).summary();
        printSummary("releitura", reread);
        checkSame(save.summary(), reread);

        double newMoney = save.summary().money() + 1_000_000.0;
        service.setMoney(save, newMoney);
        Path edited = outDir.resolve("copia-dinheiro-alterado.sav");
        service.writeCopy(save, edited);
        Bf26SaveSummary editedSummary = service.open(edited).summary();
        System.out.println("copia_editada=" + edited + " bytes=" + Files.size(edited)
                + " md5=" + md5(edited));
        System.out.println("dinheiro_antes=" + save.summary().money()
                + " dinheiro_depois=" + editedSummary.money());
        if (Double.compare(editedSummary.money(), newMoney) != 0) {
            throw new IllegalStateException("dinheiro alterado nao conferiu na releitura");
        }
        System.out.println("IDA_E_VOLTA_OK");
    }

    private static void printSummary(String label, Bf26SaveSummary summary) {
        System.out.println(label + ": ano=" + summary.currentYear()
                + " semana=" + summary.currentWeek()
                + " rodada=" + summary.currentRound()
                + " tecnico=" + summary.coachName()
                + " nacionalidade=" + summary.coachNationality()
                + " time_do_jogador=" + summary.playerTeam()
                + " save=" + summary.currentSaveName()
                + " dinheiro=" + summary.money()
                + " times=" + summary.teamCount()
                + " jogadores=" + summary.playerCount());
        summary.teams().stream()
                .filter(team -> team.userControlled() || team.fileRef() != null && team.fileRef().equals(summary.playerTeam()))
                .findFirst()
                .ifPresent(team -> {
                    System.out.println(label + ": time_controlado=" + team.name()
                            + " ref=" + team.fileRef()
                            + " dinheiro=" + team.money()
                            + " divisao=" + team.division()
                            + " elenco=" + team.squad().size());
                    team.squad().stream().limit(5).forEach(player ->
                            System.out.println(label + ": jogador=" + player.name()
                                    + " posicao=" + player.position()
                                    + " overall=" + player.overall()
                                    + " idade=" + player.age()));
                });
    }

    private static void checkSame(Bf26SaveSummary expected, Bf26SaveSummary actual) {
        boolean same = expected.currentYear() == actual.currentYear()
                && java.util.Objects.equals(expected.coachName(), actual.coachName())
                && Double.compare(expected.money(), actual.money()) == 0
                && expected.teamCount() == actual.teamCount()
                && expected.playerCount() == actual.playerCount()
                && expected.teams().equals(actual.teams());
        if (!same) {
            throw new IllegalStateException("resumo da copia difere do original");
        }
        System.out.println("conferencia_resumo=OK (ano, tecnico, dinheiro, times, jogadores e elencos iguais)");
    }

    private static String md5(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("MD5");
        digest.update(Files.readAllBytes(path));
        return HexFormat.of().formatHex(digest.digest());
    }
}
