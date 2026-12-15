package br.com.saveeditor.brasfoot.presentation.view;

import br.com.saveeditor.brasfoot.application.shared.SaveEdit;
import br.com.saveeditor.brasfoot.bf26.Bf26SaveSummary;
import br.com.saveeditor.brasfoot.domain.LeagueRules;
import br.com.saveeditor.brasfoot.domain.CareerRuleCompetition;
import br.com.saveeditor.brasfoot.presentation.model.LeagueRow;
import br.com.saveeditor.brasfoot.presentation.model.LeagueTableRow;
import br.com.saveeditor.brasfoot.presentation.model.CountryRow;
import br.com.saveeditor.brasfoot.presentation.model.CalendarRoundRow;
import br.com.saveeditor.brasfoot.presentation.model.ManagerRow;
import br.com.saveeditor.brasfoot.presentation.model.PlayerRow;
import br.com.saveeditor.brasfoot.presentation.model.TeamRow;

import java.nio.file.Path;
import java.util.List;

public interface BrasfootDesktopView {
    void showSessionOpened(String sessionId, Path savePath);

    void showSessionClosed();

    /** Save BF26 (.sav) aberto: mostrar/preencher a tela BF26. */
    default void showBf26Save(Bf26SaveSummary summary, Path sourcePath) {
    }

    /** Jogo BF26 reconhecido em "Selecionar Brasfoot": avisar e ir para a aba BF26. */
    default void showBf26GameRecognized(Path gamePath, String message) {
        showStatus(message);
    }

    /** Aviso claro para o usuário (não é erro). */
    default void showInfo(String title, String message) {
        showStatus(message);
    }

    void showEditHistory(SaveEdit.HistoryStatus history);

    void showSaveWritten(Path outputPath);

    boolean confirmGameBackup(Path savePath, Path backupPath);

    void showTeams(List<TeamRow> teams);

    void showPlayers(int teamId, List<PlayerRow> players);

    void showManagers(List<ManagerRow> managers);

    void showLeagues(List<LeagueRow> leagues);

    void showRuleCompetitions(List<CareerRuleCompetition> competitions);

    void showLeagueTable(String leagueId, List<LeagueTableRow> table);

    void showLeagueRules(String leagueId, LeagueRules rules);

    void showCountries(List<CountryRow> countries);

    void showCalendar(List<CalendarRoundRow> rounds);

    void showStatus(String message);

    void showError(String title, String message);
}
