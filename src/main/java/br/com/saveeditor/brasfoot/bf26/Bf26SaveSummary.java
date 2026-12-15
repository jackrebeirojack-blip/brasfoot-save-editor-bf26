package br.com.saveeditor.brasfoot.bf26;

import java.util.List;

/** Resumo legível de um save BF26 (.sav), extraído da classe raiz GameData. */
public record Bf26SaveSummary(
        int currentYear,
        int currentWeek,
        int currentRound,
        String coachName,
        String coachNationality,
        String playerTeam,
        String currentSaveName,
        double money,
        int teamCount,
        int playerCount,
        List<Bf26TeamSummary> teams) {

    public record Bf26TeamSummary(
            String name,
            String fileRef,
            double money,
            int division,
            int level,
            int reputation,
            boolean userControlled,
            List<Bf26PlayerSummary> squad) {
    }

    public record Bf26PlayerSummary(
            String name,
            String position,
            int overall,
            int age,
            String nationality) {
    }
}
