package br.com.saveeditor.brasfoot.bf26;

import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Caminho BF26 do editor: save {@code .sav} do jogo BF26 (brasfoot26.exe).
 *
 * <p>O save é GZIP contendo serialização Java cuja classe raiz é
 * {@code GameData} (pacote padrão). As classes espelho em
 * {@code src/main/java/*.java} foram geradas dos descritores do save com
 * {@code tools/bf26/generate_mirror.py}; como ficam no pacote padrão, este
 * serviço acessa o objeto raiz por reflexão.
 *
 * <p>A leitura usa whitelist de classes: só as classes espelho do BF26 e
 * classes {@code java.*} necessárias são aceitas na desserialização.
 */
@Service
public class Bf26SaveService {

    /** Classes do jogo presentes nos descritores do save de referência. */
    static final Set<String> GAME_CLASSES = Set.of(
            "CafSuperCup", "CaribbeanCup", "CentralAmericanCup", "CfuClubShield",
            "Coach", "CoachHistoryItem", "ConcacafChampionsCup", "ConfigLigaType",
            "ContinentalTournament", "ContinentalTournament$Stage",
            "CopaAlagoas", "CopaDoNordeste", "CopaES", "CopaFGF", "CopaGoverno",
            "CopaGraoPara", "CopaParaiba", "CopaParana", "CopaPaulista", "CopaRio",
            "CopaSantaCatarina", "CopaSulSudeste", "CopaSulamericana",
            "CopaSulamericana$Stage", "CopaVerde", "FinanceManager", "Fixture",
            "Fixture$MatchEventData", "Fixture$PlayerPerformance",
            "FriendlyTournament", "GameData", "GameData$CompetitionHistory",
            "GameData$HeadToHead", "GameData$HistoricalScorer",
            "GameData$TransferEvent", "GameData$Trophy", "GameMessage",
            "IntercontinentalTournament", "LeaguesCup", "NationalCup",
            "OfcChampionsLeague", "Player", "PlayerInfo",
            "PlayerInfo$CareerHistoryEntry", "PlayerInfo$CompetitionStats",
            "RecopaCatarinense", "RecopaGaucha", "RecopaParaibana",
            "RecopaSulamericana", "SeasonCalendar", "Stadium", "StateChampionship",
            "StateChampionshipData", "SuperCopaGraoPara", "Supercopa", "Supermundial",
            "TaçaFaresLopes", "Team", "UefaChampionsLeague",
            "UefaChampionsLeague$Stage", "UefaConferenceLeague",
            "UefaConferenceLeague$Stage", "UefaEuropaLeague",
            "UefaEuropaLeague$Stage", "UefaSuperCup");

    private static final Set<String> JAVA_CLASSES = Set.of(
            "java.awt.Color", "java.awt.color.ColorSpace",
            "java.lang.Boolean", "java.lang.Byte", "java.lang.Character",
            "java.lang.Double", "java.lang.Enum", "java.lang.Float",
            "java.lang.Integer", "java.lang.Long", "java.lang.Number",
            "java.lang.Short", "java.lang.String",
            "java.time.Ser",
            "java.util.ArrayList", "java.util.HashMap", "java.util.HashSet",
            "java.util.LinkedHashMap");

    private static final DateTimeFormatter BACKUP_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    /** Um save aberto do BF26: objeto raiz GameData e o arquivo de origem. */
    public record Bf26Save(Object root, Path source, Bf26SaveSummary summary) {
    }

    /**
     * Time do save para a UI. {@code index} é a posição estável na lista
     * {@code teams} da raiz (índice bruto, mesmo se houver nulos na lista);
     * é esse índice que os métodos de edição recebem.
     */
    public record Bf26TeamRow(int index, String name, String fileRef, double money,
                              int squadSize, boolean userControlled) {
    }

    /**
     * Jogador do elenco de um time para a UI. {@code playerIndex} é a posição
     * estável na lista {@code squad} do time de índice {@code teamIndex}.
     */
    public record Bf26PlayerRow(int teamIndex, int playerIndex, String name, String position,
                                int overall, int age, String nationality,
                                boolean injured, int suspensionGames) {
    }

    /** Jogador achado na busca do save inteiro, com o time atual. */
    public record Bf26SearchRow(int teamIndex, int playerIndex, String name, String position,
                                int overall, int age, String nationality,
                                String teamName, String teamFileRef,
                                boolean injured, int suspensionGames) {
        public Bf26PlayerRow toPlayerRow() {
            return new Bf26PlayerRow(teamIndex, playerIndex, name, position, overall, age,
                    nationality, injured, suspensionGames);
        }
    }

    /** Resultado da transferência (comprar forçado ou p/ qualquer time, sem descontar dinheiro). */
    public record Bf26TransferResult(String playerName, String fromTeamName,
                                     String toTeamName, int fromSquadSize, int toSquadSize) {
    }

    /** Limites sãos de edição (validação antes de gravar no objeto). */
    public static final int MIN_OVERALL = 1;
    public static final int MAX_OVERALL = 99;
    public static final int MIN_AGE = 14;
    public static final int MAX_AGE = 60;
    public static final double MAX_MONEY = 999_999_999_999.0;

    /** True se o arquivo é GZIP com serialização Java de raiz GameData. */
    public boolean isBf26Save(Path path) {
        try {
            byte[] payload = gunzipIfNeeded(Files.readAllBytes(path));
            return "GameData".equals(rootClassName(payload));
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /**
     * True se a seleção é o jogo BF26, em qualquer forma comum de selecionar:
     * o executável {@code brasfoot26.exe} solto (mesmo renomeado, pelos
     * marcadores internos), a pasta do jogo (contendo o executável e/ou
     * {@code META-INF/native-image/serialization-config.json}), uma pasta
     * pai contendo {@code BF26/}, ou o zip do pacote.
     *
     * <p>Só leitura de nomes/conteúdo para validar; o executável nunca é
     * executado. O caminho antigo ({@code best.*}) não passa por aqui.
     */
    public boolean isBf26GamePackage(Path path) {
        if (path == null) {
            return false;
        }
        Path absolute = path.toAbsolutePath().normalize();
        try {
            if (Files.isDirectory(absolute)) {
                return isBf26GameDirectory(absolute)
                        || isBf26GameDirectory(absolute.resolve("BF26"));
            }
            if (!Files.isRegularFile(absolute) || absolute.getFileName() == null) {
                return false;
            }
            String name = absolute.getFileName().toString().toLowerCase();
            if (name.equals("brasfoot26.exe")) {
                return true;
            }
            if (name.endsWith(".exe")) {
                return hasBf26ExecutableMarkers(absolute);
            }
            if (name.endsWith(".zip")) {
                return isBf26GameZip(absolute);
            }
            return false;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Pasta que deve ser usada como instalação para a seleção reconhecida. */
    public Path bf26InstallationDirectory(Path path) {
        Path absolute = path.toAbsolutePath().normalize();
        if (Files.isDirectory(absolute)) {
            Path nested = absolute.resolve("BF26");
            if (!isBf26GameDirectory(absolute) && isBf26GameDirectory(nested)) {
                return nested;
            }
            return absolute;
        }
        Path parent = absolute.getParent();
        return parent != null ? parent : absolute;
    }

    private boolean isBf26GameDirectory(Path directory) {
        if (!Files.isDirectory(directory)) {
            return false;
        }
        if (Files.isRegularFile(directory.resolve("brasfoot26.exe"))) {
            return true;
        }
        Path config = directory.resolve("META-INF")
                .resolve("native-image").resolve("serialization-config.json");
        try {
            return Files.isRegularFile(config)
                    && hasBf26SerializationClasses(Files.readString(config, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return false;
        }
    }

    private boolean isBf26GameZip(Path path) {
        boolean hasExecutable = false;
        try (ZipFile zip = new ZipFile(path.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String entryName = entry.getName().replace('\\', '/');
                if (entryName.equals("brasfoot26.exe")
                        || entryName.endsWith("/brasfoot26.exe")) {
                    hasExecutable = true;
                }
                if (entryName.endsWith("META-INF/native-image/serialization-config.json")) {
                    String text;
                    try (InputStream in = zip.getInputStream(entry)) {
                        text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    }
                    if (hasBf26SerializationClasses(text)) {
                        return true;
                    }
                }
            }
        } catch (IOException e) {
            return false;
        }
        return hasExecutable;
    }

    private boolean hasBf26SerializationClasses(String text) {
        return text.contains("\"GameData\"") && text.contains("\"Team\"")
                && text.contains("\"Player\"") && text.contains("\"Coach\"");
    }

    /**
     * Executável nativo renomeado: procura, só lendo os bytes, marcadores
     * fortes das classes do save BF26. Exige vários marcadores juntos para
     * não confundir com outro programa qualquer.
     */
    private boolean hasBf26ExecutableMarkers(Path path) throws IOException {
        byte[][] markers = {
                "GameData".getBytes(StandardCharsets.US_ASCII),
                "PlayerInfo".getBytes(StandardCharsets.US_ASCII),
                "FinanceManager".getBytes(StandardCharsets.US_ASCII),
                "serialization-config".getBytes(StandardCharsets.US_ASCII),
                "brasfoot26".getBytes(StandardCharsets.US_ASCII)
        };
        boolean[] found = new boolean[markers.length];
        int remaining = markers.length;
        int overlap = 64;
        byte[] previousTail = new byte[0];
        try (InputStream in = Files.newInputStream(path)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) >= 0 && remaining > 0) {
                byte[] chunk = new byte[previousTail.length + read];
                System.arraycopy(previousTail, 0, chunk, 0, previousTail.length);
                System.arraycopy(buffer, 0, chunk, previousTail.length, read);
                for (int i = 0; i < markers.length; i++) {
                    if (!found[i] && contains(chunk, markers[i])) {
                        found[i] = true;
                        remaining--;
                    }
                }
                int tailLength = Math.min(overlap, chunk.length);
                previousTail = new byte[tailLength];
                System.arraycopy(chunk, chunk.length - tailLength, previousTail, 0, tailLength);
            }
        }
        int count = 0;
        for (boolean markerFound : found) {
            if (markerFound) count++;
        }
        // GameData + pelo menos dois outros marcadores fortes.
        return found[0] && count >= 3;
    }

    private boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    /** Lê o save .sav e devolve raiz + resumo. Não altera o arquivo. */
    public Bf26Save open(Path path) {
        try {
            byte[] payload = gunzipIfNeeded(Files.readAllBytes(path));
            if (!"GameData".equals(rootClassName(payload))) {
                throw new IllegalArgumentException(
                        "Arquivo nao e um save BF26 (raiz GameData nao encontrada): " + path);
            }
            Object root = deserialize(payload);
            return new Bf26Save(root, path.toAbsolutePath().normalize(), summarize(root));
        } catch (IOException e) {
            throw new IllegalArgumentException("Nao foi possivel ler o save BF26: " + path, e);
        }
    }

    /**
     * Grava o save numa cópia nova (GZIP + serialização Java), com backup do
     * destino se ele já existir. Recusa gravar por cima do arquivo de origem.
     */
    public Path writeCopy(Bf26Save save, Path target) {
        Path absoluteTarget = target.toAbsolutePath().normalize();
        if (absoluteTarget.equals(save.source())) {
            throw new IllegalArgumentException(
                    "Gravacao por cima do save original nao permitida nesta etapa: " + target);
        }
        try {
            if (Files.isRegularFile(absoluteTarget)) {
                Path backup = absoluteTarget.resolveSibling(
                        absoluteTarget.getFileName() + ".bak-" + BACKUP_TIME.format(LocalDateTime.now()));
                Files.copy(absoluteTarget, backup, StandardCopyOption.COPY_ATTRIBUTES);
            }
            Files.write(absoluteTarget, gzip(serialize(save.root())));
            return absoluteTarget;
        } catch (IOException e) {
            throw new IllegalStateException("Nao foi possivel gravar a copia do save BF26: " + target, e);
        }
    }

    /** Altera o campo {@code money} (double) da raiz GameData (caixa). */
    public void setMoney(Bf26Save save, double value) {
        setField(save.root(), "money", checkedMoney(value));
    }

    /** Resumo relido do objeto atual (reflete edições já aplicadas). */
    public Bf26SaveSummary refreshSummary(Bf26Save save) {
        return summarize(save.root());
    }

    /** Times do save, na ordem da lista {@code teams} da raiz. */
    public List<Bf26TeamRow> teams(Bf26Save save) {
        List<?> teams = listField(save.root(), "teams");
        List<Bf26TeamRow> rows = new ArrayList<>();
        for (int i = 0; i < teams.size(); i++) {
            Object team = teams.get(i);
            if (team == null) continue;
            int squadSize = 0;
            for (Object player : squadOf(team)) if (player != null) squadSize++;
            rows.add(new Bf26TeamRow(i, stringField(team, "nome"), stringField(team, "fileRef"),
                    doubleField(team, "money"), squadSize,
                    booleanField(team, "userControlled")));
        }
        return List.copyOf(rows);
    }

    /** Elenco ({@code squad}) do time de índice {@code teamIndex}. */
    public List<Bf26PlayerRow> squad(Bf26Save save, int teamIndex) {
        List<?> squad = squadOf(teamAt(save, teamIndex));
        List<Bf26PlayerRow> rows = new ArrayList<>();
        for (int i = 0; i < squad.size(); i++) {
            Object player = squad.get(i);
            if (player == null) continue;
            rows.add(new Bf26PlayerRow(teamIndex, i, stringField(player, "nome"),
                    stringField(player, "posicao"), intField(player, "overall"),
                    intField(player, "idade"), stringField(player, "nacionalidade"),
                    booleanField(player, "injured"), intField(player, "suspensionGames")));
        }
        return List.copyOf(rows);
    }

    /**
     * Índice do time do jogador: o {@code fileRef} igual ao {@code playerTeam}
     * da raiz; se não achar, o primeiro {@code userControlled}; -1 se nenhum.
     */
    public int playerTeamIndex(Bf26Save save) {
        String playerTeam = stringField(save.root(), "playerTeam");
        List<Bf26TeamRow> rows = teams(save);
        for (Bf26TeamRow row : rows) {
            if (playerTeam != null && playerTeam.equals(row.fileRef())) return row.index();
        }
        for (Bf26TeamRow row : rows) {
            if (row.userControlled()) return row.index();
        }
        return -1;
    }

    /** Altera o campo {@code money} (double) do time selecionado. */
    public void setTeamMoney(Bf26Save save, int teamIndex, double value) {
        setField(teamAt(save, teamIndex), "money", checkedMoney(value));
    }

    /** Altera o {@code money} do time do jogador (ver {@link #playerTeamIndex}). */
    public void setPlayerTeamMoney(Bf26Save save, double value) {
        int index = playerTeamIndex(save);
        if (index < 0) {
            throw new IllegalStateException("Time do jogador nao encontrado no save BF26.");
        }
        setTeamMoney(save, index, value);
    }

    /** Altera o campo {@code overall} (int, 1-99) de um jogador do elenco. */
    public void setPlayerOverall(Bf26Save save, int teamIndex, int playerIndex, int overall) {
        if (overall < MIN_OVERALL || overall > MAX_OVERALL) {
            throw new IllegalArgumentException(
                    "Overall precisa estar entre " + MIN_OVERALL + " e " + MAX_OVERALL + ": " + overall);
        }
        setField(playerAt(save, teamIndex, playerIndex), "overall", overall);
    }

    /** Altera o campo {@code idade} (int, 14-60) de um jogador do elenco. */
    public void setPlayerAge(Bf26Save save, int teamIndex, int playerIndex, int age) {
        if (age < MIN_AGE || age > MAX_AGE) {
            throw new IllegalArgumentException(
                    "Idade precisa estar entre " + MIN_AGE + " e " + MAX_AGE + ": " + age);
        }
        setField(playerAt(save, teamIndex, playerIndex), "idade", age);
    }


    // --- funções estilo Trapaceador: busca, comprar forçado, transferir p/ qualquer time, presets, lote ---

    /**
     * Busca jogadores em todos os elencos (ou só no time do jogador) com
     * filtros combinados. Nome é busca por pedaço, sem diferenciar acento
     * nem maiúscula. Posição null/vazia/"Todas" não filtra. Idades e
     * overall mínimo fora da faixa são ajustados aos limites sãos.
     */
    public List<Bf26SearchRow> searchPlayers(Bf26Save save, String nameQuery, String position,
                                             int minAge, int maxAge, int minOverall,
                                             boolean onlyPlayerTeam) {
        String query = normalize(nameQuery);
        String wantedPosition = position == null ? "" : position.strip();
        boolean filterPosition = !wantedPosition.isEmpty()
                && !wantedPosition.equalsIgnoreCase("Todas");
        int ageFrom = Math.max(0, Math.min(minAge, maxAge));
        int ageTo = Math.max(minAge, maxAge);
        int overallFrom = Math.max(0, minOverall);
        int playerTeam = onlyPlayerTeam ? playerTeamIndex(save) : -1;
        List<?> teams = listField(save.root(), "teams");
        List<Bf26SearchRow> rows = new ArrayList<>();
        for (int t = 0; t < teams.size(); t++) {
            Object team = teams.get(t);
            if (team == null) continue;
            if (onlyPlayerTeam && t != playerTeam) continue;
            List<?> squad = squadOf(team);
            for (int i = 0; i < squad.size(); i++) {
                Object player = squad.get(i);
                if (player == null) continue;
                String name = stringField(player, "nome");
                if (!query.isEmpty() && !normalize(name).contains(query)) continue;
                String playerPosition = stringField(player, "posicao");
                if (filterPosition && !wantedPosition.equalsIgnoreCase(
                        playerPosition == null ? "" : playerPosition.strip())) continue;
                int age = intField(player, "idade");
                if (age < ageFrom || age > ageTo) continue;
                int overall = intField(player, "overall");
                if (overall < overallFrom) continue;
                rows.add(new Bf26SearchRow(t, i, name, playerPosition, overall, age,
                        stringField(player, "nacionalidade"),
                        stringField(team, "nome"), stringField(team, "fileRef"),
                        booleanField(player, "injured"),
                        intField(player, "suspensionGames")));
            }
        }
        rows.sort(java.util.Comparator
                .comparingInt(Bf26SearchRow::overall).reversed()
                .thenComparing(row -> row.name() == null ? "" : row.name()));
        return List.copyOf(rows);
    }

    private static String normalize(String text) {
        if (text == null) return "";
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).strip();
    }

    /**
     * Comprar forçado: move o jogador do elenco de origem para o elenco do
     * time do jogador, sem descontar dinheiro de ninguém. É o atalho da
     * transferência genérica ({@link #transferPlayer}) com destino fixo no
     * time do jogador.
     */
    public Bf26TransferResult forceBuy(Bf26Save save, int teamIndex, int playerIndex) {
        int destinationIndex = playerTeamIndex(save);
        if (destinationIndex < 0) {
            throw new IllegalStateException("Time do jogador nao encontrado no save BF26.");
        }
        if (teamIndex == destinationIndex) {
            throw new IllegalArgumentException("Jogador ja esta no seu time.");
        }
        return transferPlayer(save, teamIndex, playerIndex, destinationIndex);
    }

    /**
     * Transferir para qualquer time: move o jogador do elenco de origem
     * para o elenco do time de destino escolhido, sem descontar dinheiro
     * de ninguém (nem do caixa, nem da origem, nem do destino). Atualiza
     * as referências confirmadas no save: sai da lista {@code squad} da
     * origem, entra na lista {@code squad} do destino (não há campo
     * jogador->time no PlayerInfo), limpa empréstimo/lista de transferência
     * e titular/posição em campo/banco, e apaga o nome dele dos cargos do
     * time de origem (capitão, batedores, falso 9) se estiver lá. Salário
     * e contrato são mantidos como estão. Destino igual à origem é
     * recusado sem alterar nada.
     */
    public Bf26TransferResult transferPlayer(Bf26Save save, int teamIndex, int playerIndex,
                                             int destinationIndex) {
        if (teamIndex == destinationIndex) {
            throw new IllegalArgumentException(
                    "Destino e o mesmo time de origem: escolha outro time para transferir.");
        }
        Object origin = teamAt(save, teamIndex);
        Object destination = teamAt(save, destinationIndex);
        Object player = playerAt(save, teamIndex, playerIndex);
        List<Object> originSquad = mutableSquad(origin);
        List<Object> destinationSquad = mutableSquad(destination);
        boolean removed = originSquad.removeIf(candidate -> candidate == player);
        if (!removed) {
            throw new IllegalStateException("Jogador nao encontrado no elenco de origem.");
        }
        destinationSquad.add(player);
        String playerName = stringField(player, "nome");
        for (String role : List.of("captainName", "cornerTakerName",
                "freeKickTakerName", "false9PlayerName")) {
            if (playerName != null && playerName.equals(stringField(origin, role))) {
                setField(origin, role, null);
            }
        }
        setField(player, "loaned", false);
        setField(player, "loanedFromTeam", null);
        setField(player, "loanExpiration", null);
        setField(player, "transferListed", false);
        setField(player, "listedForLoan", false);
        setField(player, "titular", false);
        setField(player, "fieldPositionIndex", -1);
        setField(player, "benchPositionIndex", -1);
        return new Bf26TransferResult(playerName, stringField(origin, "nome"),
                stringField(destination, "nome"),
                countPlayers(originSquad), countPlayers(destinationSquad));
    }

    @SuppressWarnings("unchecked")
    private static List<Object> mutableSquad(Object team) {
        Object value = fieldValue(team, "squad");
        if (!(value instanceof List<?> list)) {
            throw new IllegalStateException("Elenco (squad) nao e uma lista editavel no save BF26.");
        }
        return (List<Object>) list;
    }

    private static int countPlayers(List<?> squad) {
        int count = 0;
        for (Object player : squad) if (player != null) count++;
        return count;
    }

    /** Preset: overall máximo (99) no jogador selecionado. */
    public void presetMaxOverall(Bf26Save save, int teamIndex, int playerIndex) {
        setPlayerOverall(save, teamIndex, playerIndex, MAX_OVERALL);
    }

    /**
     * Preset: curar contusão. Zera os campos confirmados de lesão do
     * PlayerInfo: injured, injuryGames, injurySeverity e injuryReturnDate.
     * Devolve true se o jogador estava lesionado.
     */
    public boolean healPlayer(Bf26Save save, int teamIndex, int playerIndex) {
        return heal(playerAt(save, teamIndex, playerIndex));
    }

    private static boolean heal(Object player) {
        boolean wasInjured = booleanField(player, "injured")
                || intField(player, "injuryGames") > 0;
        setField(player, "injured", false);
        setField(player, "injuryGames", 0);
        setField(player, "injurySeverity", 0);
        setField(player, "injuryReturnDate", null);
        return wasInjured;
    }

    /**
     * Preset: tirar suspensão. Zera os campos confirmados do PlayerInfo:
     * suspensionGames, yellowCardCount e expelled. Devolve true se havia
     * suspensão/cartão para limpar.
     */
    public boolean clearSuspension(Bf26Save save, int teamIndex, int playerIndex) {
        return clearSuspensionOf(playerAt(save, teamIndex, playerIndex));
    }

    private static boolean clearSuspensionOf(Object player) {
        boolean had = intField(player, "suspensionGames") > 0
                || intField(player, "yellowCardCount") > 0
                || booleanField(player, "expelled");
        setField(player, "suspensionGames", 0);
        setField(player, "yellowCardCount", 0);
        setField(player, "expelled", false);
        return had;
    }

    /** Lote: overall de todo o elenco do time para o mesmo valor. Devolve quantos. */
    public int setSquadOverall(Bf26Save save, int teamIndex, int overall) {
        if (overall < MIN_OVERALL || overall > MAX_OVERALL) {
            throw new IllegalArgumentException(
                    "Overall precisa estar entre " + MIN_OVERALL + " e " + MAX_OVERALL + ": " + overall);
        }
        int count = 0;
        for (Object player : squadOf(teamAt(save, teamIndex))) {
            if (player == null) continue;
            setField(player, "overall", overall);
            count++;
        }
        return count;
    }

    /** Lote: idade de todo o elenco do time para o mesmo valor. Devolve quantos. */
    public int setSquadAge(Bf26Save save, int teamIndex, int age) {
        if (age < MIN_AGE || age > MAX_AGE) {
            throw new IllegalArgumentException(
                    "Idade precisa estar entre " + MIN_AGE + " e " + MAX_AGE + ": " + age);
        }
        int count = 0;
        for (Object player : squadOf(teamAt(save, teamIndex))) {
            if (player == null) continue;
            setField(player, "idade", age);
            count++;
        }
        return count;
    }

    /** Lote: curar contusão de todo o elenco. Devolve quantos estavam lesionados. */
    public int healSquad(Bf26Save save, int teamIndex) {
        int count = 0;
        for (Object player : squadOf(teamAt(save, teamIndex))) {
            if (player != null && heal(player)) count++;
        }
        return count;
    }

    /** Lote: tirar suspensão/cartões de todo o elenco. Devolve quantos tinham algo. */
    public int clearSquadSuspension(Bf26Save save, int teamIndex) {
        int count = 0;
        for (Object player : squadOf(teamAt(save, teamIndex))) {
            if (player != null && clearSuspensionOf(player)) count++;
        }
        return count;
    }

    private static double checkedMoney(double value) {
        if (!Double.isFinite(value) || value < 0 || value > MAX_MONEY) {
            throw new IllegalArgumentException(
                    "Dinheiro precisa estar entre 0 e " + (long) MAX_MONEY + ": " + value);
        }
        return value;
    }

    private Object teamAt(Bf26Save save, int teamIndex) {
        List<?> teams = listField(save.root(), "teams");
        if (teamIndex < 0 || teamIndex >= teams.size() || teams.get(teamIndex) == null) {
            throw new IllegalArgumentException("Time nao encontrado no save BF26: indice " + teamIndex);
        }
        return teams.get(teamIndex);
    }

    private Object playerAt(Bf26Save save, int teamIndex, int playerIndex) {
        List<?> squad = squadOf(teamAt(save, teamIndex));
        if (playerIndex < 0 || playerIndex >= squad.size() || squad.get(playerIndex) == null) {
            throw new IllegalArgumentException("Jogador nao encontrado no elenco do time "
                    + teamIndex + ": indice " + playerIndex);
        }
        return squad.get(playerIndex);
    }

    private static List<?> squadOf(Object team) {
        return listField(team, "squad");
    }

    public Bf26SaveSummary summarize(Object root) {
        List<?> teams = listField(root, "teams");
        List<Bf26SaveSummary.Bf26TeamSummary> teamSummaries = new ArrayList<>();
        int playerCount = 0;
        for (Object team : teams) {
            if (team == null) continue;
            List<Bf26SaveSummary.Bf26PlayerSummary> squad = new ArrayList<>();
            for (Object player : listField(team, "squad")) {
                if (player == null) continue;
                squad.add(new Bf26SaveSummary.Bf26PlayerSummary(
                        stringField(player, "nome"),
                        stringField(player, "posicao"),
                        intField(player, "overall"),
                        intField(player, "idade"),
                        stringField(player, "nacionalidade")));
            }
            playerCount += squad.size();
            teamSummaries.add(new Bf26SaveSummary.Bf26TeamSummary(
                    stringField(team, "nome"),
                    stringField(team, "fileRef"),
                    doubleField(team, "money"),
                    intField(team, "divisao"),
                    intField(team, "nivel"),
                    intField(team, "reputation"),
                    booleanField(team, "userControlled"),
                    List.copyOf(squad)));
        }
        return new Bf26SaveSummary(
                intField(root, "currentYear"),
                intField(root, "currentWeek"),
                intField(root, "currentRound"),
                stringField(root, "coachName"),
                stringField(root, "coachNationality"),
                stringField(root, "playerTeam"),
                stringField(root, "currentSaveName"),
                doubleField(root, "money"),
                teamSummaries.size(),
                playerCount,
                List.copyOf(teamSummaries));
    }

    // --- serialização com whitelist ---

    private Object deserialize(byte[] payload) throws IOException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(payload)) {
            @Override
            protected Class<?> resolveClass(ObjectStreamClass desc)
                    throws IOException, ClassNotFoundException {
                String name = desc.getName();
                if (!isAllowed(name)) {
                    throw new InvalidClassException(name,
                            "classe fora da lista permitida do save BF26");
                }
                return super.resolveClass(desc);
            }

            @Override
            protected Class<?> resolveProxyClass(String[] interfaces) throws IOException {
                throw new InvalidClassException("proxy nao permitido em save BF26");
            }
        }) {
            return in.readObject();
        } catch (ClassNotFoundException e) {
            throw new IOException("Classe do save BF26 nao encontrada nas classes espelho", e);
        }
    }

    private boolean isAllowed(String name) {
        if (GAME_CLASSES.contains(name) || JAVA_CLASSES.contains(name)) {
            return true;
        }
        if (name.startsWith("[")) {
            String component = name.replaceAll("^\\[+", "");
            if (component.length() == 1) return true; // array primitivo
            if (component.startsWith("L") && component.endsWith(";")) {
                String componentName = component.substring(1, component.length() - 1)
                        .replace('/', '.');
                return GAME_CLASSES.contains(componentName) || JAVA_CLASSES.contains(componentName);
            }
        }
        return false;
    }

    private byte[] serialize(Object root) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(buffer)) {
            out.writeObject(root);
        }
        return buffer.toByteArray();
    }

    // --- envelope GZIP e reconhecimento da raiz ---

    static byte[] gunzipIfNeeded(byte[] bytes) throws IOException {
        if (bytes.length < 2 || (bytes[0] & 0xff) != 0x1f || (bytes[1] & 0xff) != 0x8b) {
            return bytes;
        }
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(bytes));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            gzip.transferTo(output);
            return output.toByteArray();
        }
    }

    static byte[] gzip(byte[] payload) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer)) {
            gzip.write(payload);
        }
        return buffer.toByteArray();
    }

    /** Nome da classe raiz do fluxo de serialização, ou null se não for. */
    static String rootClassName(byte[] payload) {
        // AC ED 00 05 73 (TC_OBJECT) 72 (TC_CLASSDESC) <utf nome>
        if (payload.length < 9
                || (payload[0] & 0xff) != 0xac || (payload[1] & 0xff) != 0xed
                || payload[4] != 0x73 || payload[5] != 0x72) {
            return null;
        }
        int length = ((payload[6] & 0xff) << 8) | (payload[7] & 0xff);
        if (payload.length < 8 + length) {
            return null;
        }
        return new String(payload, 8, length, StandardCharsets.UTF_8);
    }

    // --- reflexão nos campos das classes espelho ---

    private static Object fieldValue(Object target, String name) {
        try {
            Field field = target.getClass().getField(name);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Campo " + name + " nao encontrado em " + target.getClass().getName(), e);
        }
    }

    private static void setField(Object target, String name, Object value) {
        try {
            target.getClass().getField(name).set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Campo " + name + " nao encontrado em " + target.getClass().getName(), e);
        }
    }

    private static int intField(Object target, String name) {
        Object value = fieldValue(target, name);
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static double doubleField(Object target, String name) {
        Object value = fieldValue(target, name);
        return value instanceof Number number ? number.doubleValue() : 0.0;
    }

    private static boolean booleanField(Object target, String name) {
        return Boolean.TRUE.equals(fieldValue(target, name));
    }

    private static String stringField(Object target, String name) {
        Object value = fieldValue(target, name);
        return value != null ? value.toString() : null;
    }

    private static List<?> listField(Object target, String name) {
        Object value = fieldValue(target, name);
        return value instanceof List<?> list ? list : List.of();
    }
}
