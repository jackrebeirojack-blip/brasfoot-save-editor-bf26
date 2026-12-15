// Classe espelho do BF26 gerada dos descritores do save (.sav).
// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.

public class ContinentalTournament implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public boolean active;
    public boolean celebrationShown;
    public int continentId;
    public int currentRound;
    public boolean finished;
    public boolean isAfcChallenge;
    public boolean isAfcReal;
    public boolean isAfcTwo;
    public boolean isCafConfederation;
    public boolean isCafReal;
    public boolean isOfcProLeague;
    public int totalRounds;
    public boolean trophyAwarded;
    public int year;
    public java.util.List byeTeams;
    public SeasonCalendar calendar;
    public java.util.List currentPhaseWinners;
    public ContinentalTournament.Stage currentStage;
    public java.util.List directEast;
    public java.util.List directEastChallenge;
    public java.util.List directEastTwo;
    public java.util.List directWest;
    public java.util.List directWestChallenge;
    public java.util.List directWestTwo;
    public java.util.Map fixturesByRound;
    public java.util.Map groups;
    public java.lang.String name;
    public java.util.List prelimEast;
    public java.util.List prelimEastTwo;
    public java.util.List prelimWest;
    public java.util.List prelimWestChallenge;
    public java.util.List prelimWestTwo;
    public java.util.List startingGroupStage;
    public java.util.List startingPhase1;
    public java.util.List startingPhase2;
    public java.util.List teams;

    public enum Stage {
        GROUP_STAGE, PRELIM_1;
    }
}
