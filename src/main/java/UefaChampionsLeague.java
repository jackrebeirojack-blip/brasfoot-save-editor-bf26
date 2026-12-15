// Classe espelho do BF26 gerada dos descritores do save (.sav).
// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.

public class UefaChampionsLeague implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public boolean active;
    public boolean celebrationShown;
    public int currentRound;
    public boolean isFinished;
    public int startYear;
    public int totalRounds;
    public boolean trophyAwarded;
    public java.util.List allFixtures;
    public UefaChampionsLeague.Stage currentStage;
    public java.util.Map draws;
    public java.util.Map goalsAgainst;
    public java.util.Map goalsFor;
    public java.util.List leaguePhaseTeams;
    public java.util.Map losses;
    public java.util.Map matchesPlayed;
    public java.lang.String name;
    public java.lang.String neutralCityFinal;
    public java.util.Map points;
    public java.util.List q1Teams;
    public java.util.List q2ChampionsTeams;
    public java.util.List q2LeagueTeams;
    public java.util.List q2Teams;
    public java.util.List q3ChampionsTeams;
    public java.util.List q3LeagueTeams;
    public java.util.List q3Teams;
    public java.util.List q4ChampionsTeams;
    public java.util.List q4LeagueTeams;
    public java.util.List q4Teams;
    public java.util.List qualifiedForFinal;
    public java.util.List qualifiedForPreR16;
    public java.util.List qualifiedForQuarters;
    public java.util.List qualifiedForR16;
    public java.util.List qualifiedForSemis;
    public Team runnerUp;
    public Team winner;
    public java.util.Map wins;

    public enum Stage {
        QUAL_1;
    }
}
