// Classe espelho do BF26 gerada dos descritores do save (.sav).
// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.

public class UefaConferenceLeague implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public boolean active;
    public boolean celebrationShown;
    public int currentRound;
    public boolean isFinished;
    public int startYear;
    public int totalRounds;
    public boolean trophyAwarded;
    public java.util.List allFixtures;
    public UefaConferenceLeague.Stage currentStage;
    public java.util.Map draws;
    public java.util.Map goalsAgainst;
    public java.util.Map goalsFor;
    public java.util.List leaguePhaseDirectTeams;
    public java.util.List leaguePhaseTeams;
    public java.util.Map losses;
    public java.util.Map matchesPlayed;
    public java.lang.String name;
    public java.lang.String neutralCityFinal;
    public java.util.List playOffDirectTeams;
    public java.util.Map points;
    public java.util.List q1Teams;
    public java.util.List q2ChampionsTeams;
    public java.util.List q2LeagueDirectTeams;
    public java.util.List q3DirectTeams;
    public java.util.List qualifiedForR16;
    public Team runnerUp;
    public Team winner;
    public java.util.Map wins;

    public enum Stage {
        QUAL_1;
    }
}
