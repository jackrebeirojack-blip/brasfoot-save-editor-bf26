package br.com.saveeditor.brasfoot.infrastructure.adapters.in.swing;

import br.com.saveeditor.brasfoot.bf26.Bf26SaveService;
import br.com.saveeditor.brasfoot.bf26.Bf26SaveSummary;
import br.com.saveeditor.brasfoot.presentation.presenter.BrasfootPresenter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Tela de edição do save BF26 (.sav): resumo, busca e tabela de times,
 * elenco do time selecionado, edição de dinheiro (raiz e time) e de
 * overall/idade do jogador selecionado, mais as funções estilo
 * Trapaceador: busca de jogadores com filtros, comprar forçado para o
 * time do jogador, presets (overall máximo, curar contusão, tirar
 * suspensão) e edição em lote no elenco. Grava sempre numa cópia nova;
 * sobrescrever o arquivo original aberto é recusado aqui e no serviço.
 */
final class Bf26EditorPanel extends JPanel {

    private final BrasfootPresenter presenter;
    private final Consumer<String> status;
    private final BiConsumer<String, String> error;

    private final JLabel summaryLabel = new JLabel("Nenhum save BF26 aberto. Abra um save .sav do BF26.");
    private final SearchField teamSearch = new SearchField("Pesquisar time por nome ou arquivo", 24);
    private final JLabel teamCount = new JLabel();
    private final RecordTable<Bf26SaveService.Bf26TeamRow> teamTable = new RecordTable<>(
            Bf26SaveService.Bf26TeamRow::index,
            team -> new Object[]{team.name(), team.fileRef(), (long) team.money(),
                    team.squadSize(), team.userControlled() ? "Seu time" : ""},
            "Time", "Arquivo", "Dinheiro", "Elenco", "");
    private final RecordTable<Bf26SaveService.Bf26PlayerRow> squadTable = new RecordTable<>(
            player -> player.teamIndex() + ":" + player.playerIndex(),
            player -> new Object[]{player.name(), player.position(), player.overall(),
                    player.age(), player.nationality(),
                    player.injured() ? "Lesionado" : "",
                    player.suspensionGames() > 0 ? player.suspensionGames() + " jogo(s)" : ""},
            "Jogador", "Posição", "Overall", "Idade", "Nacionalidade",
            "Contusão", "Suspensão");

    private final JTextField rootMoneyField = new JTextField(14);
    private final JButton applyRootMoney = new JButton("Aplicar caixa");
    private final JTextField teamMoneyField = new JTextField(14);
    private final JButton applyTeamMoney = new JButton("Aplicar dinheiro do time");
    private final JLabel selectedTeamLabel = new JLabel("Time: nenhum");
    private final JLabel selectedPlayerLabel = new JLabel("Jogador: nenhum");
    private final JSpinner overallSpinner = new JSpinner(new SpinnerNumberModel(
            50, Bf26SaveService.MIN_OVERALL, Bf26SaveService.MAX_OVERALL, 1));
    private final JSpinner ageSpinner = new JSpinner(new SpinnerNumberModel(
            20, Bf26SaveService.MIN_AGE, Bf26SaveService.MAX_AGE, 1));
    private final JButton applyPlayer = new JButton("Aplicar overall/idade");
    private final JButton saveCopyButton = new JButton("Salvar cópia…");

    // Funções estilo Trapaceador.
    private final JTextField playerSearchName = new JTextField(16);
    private final JComboBox<String> playerSearchPosition = new JComboBox<>(
            new String[]{"Todas", "G", "L", "Z", "M", "A"});
    private final JSpinner minAgeSpinner = new JSpinner(new SpinnerNumberModel(14, 0, 99, 1));
    private final JSpinner maxAgeSpinner = new JSpinner(new SpinnerNumberModel(60, 0, 99, 1));
    private final JSpinner minOverallSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 99, 1));
    private final JCheckBox onlyMyTeam = new JCheckBox("Só meu time");
    private final JButton searchPlayersButton = new JButton("Buscar jogadores");
    private final JLabel searchCount = new JLabel();
    private final RecordTable<Bf26SaveService.Bf26SearchRow> searchTable = new RecordTable<>(false,
            row -> row.teamIndex() + ":" + row.playerIndex(),
            row -> new Object[]{row.name(), row.teamName(), row.position(), row.overall(),
                    row.age(), row.nationality(),
                    row.injured() ? "Lesionado" : "",
                    row.suspensionGames() > 0 ? row.suspensionGames() + " jogo(s)" : ""},
            "Jogador", "Time atual", "Posição", "Overall", "Idade", "Nacionalidade",
            "Contusão", "Suspensão");
    private final JButton forceBuyButton = new JButton("Comprar forçado p/ meu time");
    private final JButton presetMaxButton = new JButton("Overall 99");
    private final JButton healButton = new JButton("Curar contusão");
    private final JButton clearSuspensionButton = new JButton("Tirar suspensão");
    private final JButton batchOverallButton = new JButton("Overall p/ todo o elenco");
    private final JButton batchAgeButton = new JButton("Idade p/ todo o elenco");
    private final JButton batchHealButton = new JButton("Curar todo o elenco");
    private final JButton batchSuspensionButton = new JButton("Tirar suspensão do elenco");
    private int searchTotal;

    private Path sourcePath;
    private Bf26SaveService.Bf26TeamRow selectedTeam;
    private Bf26SaveService.Bf26PlayerRow selectedPlayer;
    private boolean loading;

    Bf26EditorPanel(BrasfootPresenter presenter, Consumer<String> status,
                    BiConsumer<String, String> error) {
        super(new BorderLayout(6, 6));
        this.presenter = presenter;
        this.status = status;
        this.error = error;
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        JPanel top = new JPanel(new BorderLayout(4, 4));
        top.add(summaryLabel, BorderLayout.NORTH);
        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        JLabel searchLabel = new JLabel("Pesquisar");
        searchLabel.setLabelFor(teamSearch);
        searchRow.add(searchLabel);
        searchRow.add(teamSearch);
        searchRow.add(teamCount);
        top.add(searchRow, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                teamTable.scrollPane(), squadTable.scrollPane());
        split.setResizeWeight(0.55);
        JSplitPane vertical = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                split, searchPanel());
        vertical.setResizeWeight(0.6);
        add(vertical, BorderLayout.CENTER);
        add(editPanel(), BorderLayout.SOUTH);

        teamSearch.onSearch(this::filterTeams);
        teamTable.onSelection(this::onTeamSelected);
        squadTable.onSelection(this::onPlayerSelected);
        applyRootMoney.addActionListener(e -> applyRootMoney());
        applyTeamMoney.addActionListener(e -> applyTeamMoney());
        applyPlayer.addActionListener(e -> applyPlayer());
        saveCopyButton.addActionListener(e -> chooseAndSaveCopy());
        searchPlayersButton.addActionListener(e -> searchPlayers());
        searchTable.onSelection(row -> {
            if (row != null) onPlayerSelected(row.toPlayerRow());
        });
        forceBuyButton.addActionListener(e -> forceBuy());
        presetMaxButton.addActionListener(e -> presetMax());
        healButton.addActionListener(e -> healSelected());
        clearSuspensionButton.addActionListener(e -> clearSuspensionSelected());
        batchOverallButton.addActionListener(e -> batchOverall());
        batchAgeButton.addActionListener(e -> batchAge());
        batchHealButton.addActionListener(e -> batchHeal());
        batchSuspensionButton.addActionListener(e -> batchSuspension());
        updateEnabled();
    }

    private JPanel searchPanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBorder(BorderFactory.createTitledBorder(
                "Buscar jogadores (estilo Trapaceador)"));
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        filters.add(new JLabel("Nome:"));
        filters.add(playerSearchName);
        filters.add(new JLabel("Posição:"));
        filters.add(playerSearchPosition);
        filters.add(new JLabel("Idade de"));
        filters.add(minAgeSpinner);
        filters.add(new JLabel("a"));
        filters.add(maxAgeSpinner);
        filters.add(new JLabel("Overall mínimo:"));
        filters.add(minOverallSpinner);
        filters.add(onlyMyTeam);
        filters.add(searchPlayersButton);
        filters.add(searchCount);
        panel.add(filters, BorderLayout.NORTH);
        panel.add(searchTable.scrollPane(), BorderLayout.CENTER);
        return panel;
    }

    private JPanel editPanel() {
        JPanel panel = new JPanel(new GridLayout(5, 1, 2, 2));
        panel.setBorder(BorderFactory.createTitledBorder("Editar (vale ao salvar a cópia)"));

        JPanel moneyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        moneyRow.add(new JLabel("Caixa (money da raiz):"));
        moneyRow.add(rootMoneyField);
        moneyRow.add(applyRootMoney);
        moneyRow.add(selectedTeamLabel);
        moneyRow.add(new JLabel("Dinheiro do time:"));
        moneyRow.add(teamMoneyField);
        moneyRow.add(applyTeamMoney);
        panel.add(moneyRow);

        JPanel playerRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        playerRow.add(selectedPlayerLabel);
        playerRow.add(new JLabel("Overall (1-99):"));
        playerRow.add(overallSpinner);
        playerRow.add(new JLabel("Idade (14-60):"));
        playerRow.add(ageSpinner);
        playerRow.add(applyPlayer);
        panel.add(playerRow);

        JPanel trapRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        trapRow.add(forceBuyButton);
        trapRow.add(new JLabel("Presets do jogador:"));
        trapRow.add(presetMaxButton);
        trapRow.add(healButton);
        trapRow.add(clearSuspensionButton);
        panel.add(trapRow);

        JPanel batchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        batchRow.add(new JLabel("Lote no elenco do time selecionado (usa overall/idade acima):"));
        batchRow.add(batchOverallButton);
        batchRow.add(batchAgeButton);
        batchRow.add(batchHealButton);
        batchRow.add(batchSuspensionButton);
        panel.add(batchRow);

        JPanel saveRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        saveRow.add(saveCopyButton);
        saveRow.add(new JLabel("Grava numa cópia nova; o save original aberto não é sobrescrito."));
        panel.add(saveRow);
        return panel;
    }

    /** Preenche a tela com o save BF26 recém-aberto e seleciona o time do jogador. */
    void showSave(Bf26SaveSummary summary, Path source) {
        loading = true;
        try {
            sourcePath = source == null ? null : source.toAbsolutePath().normalize();
            teamSearch.setText("");
            teamTable.filter(team -> true);
            refreshSummary(summary);
            List<Bf26SaveService.Bf26TeamRow> teams = presenter.bf26Teams();
            teamTable.setRows(teams, true);
            updateTeamCount(teams.size());
            int playerTeam = presenter.bf26PlayerTeamIndex();
            if (playerTeam >= 0) {
                teamTable.revealRecord(playerTeam);
            }
            if (selectedTeam == null && !teams.isEmpty()) {
                onTeamSelected(teams.get(0));
            }
        } finally {
            loading = false;
        }
        updateEnabled();
    }

    void clear() {
        sourcePath = null;
        selectedTeam = null;
        selectedPlayer = null;
        summaryLabel.setText("Nenhum save BF26 aberto. Abra um save .sav do BF26.");
        teamSearch.setText("");
        teamTable.filter(team -> true);
        teamTable.setRows(List.of(), true);
        squadTable.setRows(List.of(), true);
        teamCount.setText("");
        rootMoneyField.setText("");
        teamMoneyField.setText("");
        selectedTeamLabel.setText("Time: nenhum");
        selectedPlayerLabel.setText("Jogador: nenhum");
        playerSearchName.setText("");
        searchTable.setRows(List.of(), true);
        searchCount.setText("");
        searchTotal = 0;
        updateEnabled();
    }

    private void refreshSummary(Bf26SaveSummary summary) {
        if (summary == null) return;
        summaryLabel.setText("Ano " + summary.currentYear()
                + " · Técnico " + text(summary.coachName())
                + " · Time do jogador " + text(summary.playerTeam())
                + " · Caixa " + formatMoney(summary.money())
                + " · " + summary.teamCount() + " times · " + summary.playerCount() + " jogadores"
                + (sourcePath == null ? "" : " · " + sourcePath.getFileName()));
        rootMoneyField.setText(Long.toString((long) summary.money()));
    }

    private void filterTeams() {
        if (loading) return;
        var query = teamSearch.matcher();
        teamTable.filter(team -> query.test(team.name()) || query.test(team.fileRef()));
        updateTeamCount(teamTable.getRowCount());
    }

    private void updateTeamCount(int count) {
        teamCount.setText(count == 1 ? "1 time" : count + " times");
    }

    private void onTeamSelected(Bf26SaveService.Bf26TeamRow team) {
        selectedTeam = team;
        selectedPlayer = null;
        if (team == null) {
            squadTable.setRows(List.of(), true);
            selectedTeamLabel.setText("Time: nenhum");
            teamMoneyField.setText("");
        } else {
            selectedTeamLabel.setText("Time: " + text(team.name()));
            teamMoneyField.setText(Long.toString((long) team.money()));
            squadTable.setRows(presenter.bf26Squad(team.index()), true);
        }
        updateEnabled();
    }

    private void onPlayerSelected(Bf26SaveService.Bf26PlayerRow player) {
        selectedPlayer = player;
        if (player == null) {
            selectedPlayerLabel.setText("Jogador: nenhum");
        } else {
            selectedPlayerLabel.setText("Jogador: " + text(player.name()));
            overallSpinner.setValue(clamp(player.overall(),
                    Bf26SaveService.MIN_OVERALL, Bf26SaveService.MAX_OVERALL));
            ageSpinner.setValue(clamp(player.age(),
                    Bf26SaveService.MIN_AGE, Bf26SaveService.MAX_AGE));
        }
        updateEnabled();
    }

    private void applyRootMoney() {
        try {
            double value = parseMoney(rootMoneyField.getText());
            presenter.setBf26RootMoney(value);
            refreshSummary(presenter.bf26Summary());
            status.accept("Caixa BF26 alterado para " + formatMoney(value)
                    + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Dinheiro inválido", e.getMessage());
        }
    }

    private void applyTeamMoney() {
        if (selectedTeam == null) return;
        try {
            double value = parseMoney(teamMoneyField.getText());
            String teamName = selectedTeam.name();
            presenter.setBf26TeamMoney(selectedTeam.index(), value);
            reloadTeamsKeepingSelection();
            status.accept("Dinheiro de " + text(teamName) + " alterado para "
                    + formatMoney(value) + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Dinheiro inválido", e.getMessage());
        }
    }

    private void applyPlayer() {
        if (selectedPlayer == null) return;
        try {
            int overall = ((Number) overallSpinner.getValue()).intValue();
            int age = ((Number) ageSpinner.getValue()).intValue();
            presenter.setBf26PlayerOverall(selectedPlayer.teamIndex(),
                    selectedPlayer.playerIndex(), overall);
            presenter.setBf26PlayerAge(selectedPlayer.teamIndex(),
                    selectedPlayer.playerIndex(), age);
            int teamIndex = selectedPlayer.teamIndex();
            String playerName = selectedPlayer.name();
            String playerKey = teamIndex + ":" + selectedPlayer.playerIndex();
            squadTable.setRows(presenter.bf26Squad(teamIndex), false);
            squadTable.revealRecord(playerKey);
            status.accept(text(playerName) + ": overall " + overall
                    + ", idade " + age + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Jogador inválido", e.getMessage());
        }
    }

    private void searchPlayers() {
        try {
            List<Bf26SaveService.Bf26SearchRow> rows = presenter.searchBf26Players(
                    playerSearchName.getText(),
                    (String) playerSearchPosition.getSelectedItem(),
                    ((Number) minAgeSpinner.getValue()).intValue(),
                    ((Number) maxAgeSpinner.getValue()).intValue(),
                    ((Number) minOverallSpinner.getValue()).intValue(),
                    onlyMyTeam.isSelected());
            searchTotal = rows.size();
            int shown = Math.min(rows.size(), 1000);
            searchTable.setRows(rows.subList(0, shown), true);
            searchCount.setText(rows.size() == shown
                    ? rows.size() + " jogador(es)"
                    : rows.size() + " jogador(es), mostrando os " + shown + " de maior overall");
            status.accept("Busca BF26: " + rows.size() + " jogador(es) encontrado(s).");
        } catch (RuntimeException e) {
            error.accept("Busca de jogadores", e.getMessage());
        }
        updateEnabled();
    }

    private void forceBuy() {
        if (selectedPlayer == null) return;
        try {
            Bf26SaveService.Bf26TransferResult result = presenter.forceBuyBf26Player(
                    selectedPlayer.teamIndex(), selectedPlayer.playerIndex());
            int playerTeam = presenter.bf26PlayerTeamIndex();
            reloadTeamsKeepingSelection();
            if (playerTeam >= 0) teamTable.revealRecord(playerTeam);
            searchTable.setRows(List.of(), true);
            searchCount.setText("");
            refreshSummary(presenter.bf26Summary());
            status.accept(text(result.playerName()) + " comprado de "
                    + text(result.fromTeamName()) + " para " + text(result.toTeamName())
                    + " sem descontar dinheiro. Elencos: origem "
                    + result.fromSquadSize() + ", destino " + result.toSquadSize()
                    + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Comprar forçado", e.getMessage());
        }
        updateEnabled();
    }

    private void presetMax() {
        if (selectedPlayer == null) return;
        try {
            presenter.presetBf26MaxOverall(selectedPlayer.teamIndex(),
                    selectedPlayer.playerIndex());
            overallSpinner.setValue(Bf26SaveService.MAX_OVERALL);
            refreshSelectedSquad();
            status.accept(text(selectedPlayer.name())
                    + ": overall 99. Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Preset overall", e.getMessage());
        }
    }

    private void healSelected() {
        if (selectedPlayer == null) return;
        try {
            boolean was = presenter.healBf26Player(selectedPlayer.teamIndex(),
                    selectedPlayer.playerIndex());
            refreshSelectedSquad();
            status.accept(text(selectedPlayer.name()) + (was
                    ? ": contusão curada." : ": não estava lesionado.")
                    + " Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Curar contusão", e.getMessage());
        }
    }

    private void clearSuspensionSelected() {
        if (selectedPlayer == null) return;
        try {
            boolean had = presenter.clearBf26Suspension(selectedPlayer.teamIndex(),
                    selectedPlayer.playerIndex());
            refreshSelectedSquad();
            status.accept(text(selectedPlayer.name()) + (had
                    ? ": suspensão/cartões zerados." : ": não tinha suspensão nem cartões.")
                    + " Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Tirar suspensão", e.getMessage());
        }
    }

    private void batchOverall() {
        if (selectedTeam == null) return;
        try {
            int overall = ((Number) overallSpinner.getValue()).intValue();
            int count = presenter.setBf26SquadOverall(selectedTeam.index(), overall);
            refreshSelectedSquad();
            status.accept(count + " jogador(es) de " + text(selectedTeam.name())
                    + " com overall " + overall + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Lote overall", e.getMessage());
        }
    }

    private void batchAge() {
        if (selectedTeam == null) return;
        try {
            int age = ((Number) ageSpinner.getValue()).intValue();
            int count = presenter.setBf26SquadAge(selectedTeam.index(), age);
            refreshSelectedSquad();
            status.accept(count + " jogador(es) de " + text(selectedTeam.name())
                    + " com idade " + age + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Lote idade", e.getMessage());
        }
    }

    private void batchHeal() {
        if (selectedTeam == null) return;
        try {
            int count = presenter.healBf26Squad(selectedTeam.index());
            refreshSelectedSquad();
            status.accept(count + " jogador(es) curado(s) em "
                    + text(selectedTeam.name()) + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Lote curar", e.getMessage());
        }
    }

    private void batchSuspension() {
        if (selectedTeam == null) return;
        try {
            int count = presenter.clearBf26SquadSuspension(selectedTeam.index());
            refreshSelectedSquad();
            status.accept("Suspensão/cartões zerados em " + count
                    + " jogador(es) de " + text(selectedTeam.name())
                    + ". Use Salvar cópia para gravar.");
        } catch (RuntimeException e) {
            error.accept("Lote suspensão", e.getMessage());
        }
    }

    private void refreshSelectedSquad() {
        if (selectedTeam != null) {
            String key = selectedPlayer == null ? null
                    : selectedPlayer.teamIndex() + ":" + selectedPlayer.playerIndex();
            squadTable.setRows(presenter.bf26Squad(selectedTeam.index()), false);
            if (key != null) squadTable.revealRecord(key);
        }
        updateEnabled();
    }

    private void reloadTeamsKeepingSelection() {
        Integer keep = selectedTeam == null ? null : selectedTeam.index();
        teamTable.setRows(presenter.bf26Teams(), false);
        filterTeams();
        if (keep != null) teamTable.revealRecord(keep);
    }

    private void chooseAndSaveCopy() {
        if (sourcePath == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Salvar cópia do save BF26");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter("Save BF26 (*.sav)", "sav"));
        Path parent = sourcePath.getParent();
        if (parent != null) chooser.setCurrentDirectory(parent.toFile());
        chooser.setSelectedFile(parent == null
                ? Path.of(suggestedCopyName(sourcePath)).toFile()
                : parent.resolve(suggestedCopyName(sourcePath)).toFile());
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path target = chooser.getSelectedFile().toPath();
            if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".sav")) {
                target = target.resolveSibling(target.getFileName() + ".sav");
            }
            saveCopyTo(target);
        }
    }

    /**
     * Grava a cópia no destino. Recusa o arquivo original aberto (avisa e não
     * grava); destino existente diferente é gravado com backup pelo serviço.
     * Devolve o caminho gravado, ou null se recusado/falhou.
     */
    Path saveCopyTo(Path target) {
        Path absolute = target.toAbsolutePath().normalize();
        if (sourcePath != null && absolute.equals(sourcePath)) {
            error.accept("Salvar cópia BF26",
                    "Esse é o save original aberto (" + sourcePath.getFileName()
                            + "). Escolha um nome novo para a cópia; nada foi gravado.");
            return null;
        }
        Path written = presenter.writeBf26Copy(absolute);
        if (written != null) {
            status.accept("Cópia do save BF26 gravada: " + written);
        }
        return written;
    }

    /** Nome sugerido da cópia: {@code save.sav} vira {@code save-editado.sav}. */
    static String suggestedCopyName(Path source) {
        String name = source.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return base + "-editado.sav";
    }

    private void updateEnabled() {
        boolean open = sourcePath != null;
        applyRootMoney.setEnabled(open);
        rootMoneyField.setEnabled(open);
        applyTeamMoney.setEnabled(open && selectedTeam != null);
        teamMoneyField.setEnabled(open && selectedTeam != null);
        applyPlayer.setEnabled(open && selectedPlayer != null);
        overallSpinner.setEnabled(open && selectedPlayer != null);
        ageSpinner.setEnabled(open && selectedPlayer != null);
        saveCopyButton.setEnabled(open);
        teamSearch.setEnabled(open);
        searchPlayersButton.setEnabled(open);
        playerSearchName.setEnabled(open);
        playerSearchPosition.setEnabled(open);
        minAgeSpinner.setEnabled(open);
        maxAgeSpinner.setEnabled(open);
        minOverallSpinner.setEnabled(open);
        onlyMyTeam.setEnabled(open);
        boolean player = open && selectedPlayer != null;
        forceBuyButton.setEnabled(player
                && selectedPlayer.teamIndex() != presenter.bf26PlayerTeamIndex());
        presetMaxButton.setEnabled(player);
        healButton.setEnabled(player);
        clearSuspensionButton.setEnabled(player);
        boolean team = open && selectedTeam != null;
        batchOverallButton.setEnabled(team);
        batchAgeButton.setEnabled(team);
        batchHealButton.setEnabled(team);
        batchSuspensionButton.setEnabled(team);
    }

    // Acessores para teste headless (mesmo pacote).
    Bf26SaveService.Bf26TeamRow selectedTeam() { return selectedTeam; }
    Bf26SaveService.Bf26PlayerRow selectedPlayer() { return selectedPlayer; }
    int visibleTeamCount() { return teamTable.getRowCount(); }
    int visibleSquadCount() { return squadTable.getRowCount(); }
    String summaryText() { return summaryLabel.getText(); }

    void selectTeam(int teamIndex) { teamTable.revealRecord(teamIndex); }

    void selectPlayer(int playerIndex) {
        if (selectedTeam != null) {
            squadTable.revealRecord(selectedTeam.index() + ":" + playerIndex);
        }
    }

    void setTeamMoneyText(String text) { teamMoneyField.setText(text); }
    void setRootMoneyText(String text) { rootMoneyField.setText(text); }
    void setOverallValue(int value) { overallSpinner.setValue(value); }
    void setAgeValue(int value) { ageSpinner.setValue(value); }
    void clickApplyTeamMoney() { applyTeamMoney.doClick(); }
    void clickApplyRootMoney() { applyRootMoney.doClick(); }
    void clickApplyPlayer() { applyPlayer.doClick(); }
    void setTeamSearchText(String text) { teamSearch.setText(text); }
    int searchResultCount() { return searchTotal; }
    int visibleSearchCount() { return searchTable.getRowCount(); }
    void setPlayerSearchName(String text) { playerSearchName.setText(text); }
    void setPlayerSearchPosition(String position) { playerSearchPosition.setSelectedItem(position); }
    void setMinOverall(int value) { minOverallSpinner.setValue(value); }
    void setOnlyMyTeam(boolean value) { onlyMyTeam.setSelected(value); }
    void clickSearchPlayers() { searchPlayersButton.doClick(); }
    void selectSearchResult(int viewIndex) {
        if (viewIndex >= 0 && viewIndex < searchTable.getRowCount()) {
            searchTable.setRowSelectionInterval(viewIndex, viewIndex);
        }
    }
    void clickForceBuy() { forceBuyButton.doClick(); }
    void clickPresetMax() { presetMaxButton.doClick(); }
    void clickHeal() { healButton.doClick(); }
    void clickClearSuspension() { clearSuspensionButton.doClick(); }
    void clickBatchOverall() { batchOverallButton.doClick(); }
    void clickBatchAge() { batchAgeButton.doClick(); }
    void clickBatchHeal() { batchHealButton.doClick(); }
    void clickBatchSuspension() { batchSuspensionButton.doClick(); }

    private static double parseMoney(String text) {
        String cleaned = text == null ? "" : text.strip().replace(".", "").replace(",", ".")
                .replace(" ", "");
        if (cleaned.isEmpty()) throw new IllegalArgumentException("Informe o valor do dinheiro.");
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor de dinheiro inválido: " + text);
        }
    }

    private static String formatMoney(double value) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR")).format((long) value);
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
