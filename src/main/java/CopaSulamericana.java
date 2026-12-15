// Classe espelho do BF26 gerada dos descritores do save (.sav).
// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.

public class CopaSulamericana implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public int TOTAL_ROUNDS;
    public boolean active;
    public boolean celebrationShown;
    public int continentId;
    public int currentRound;
    public boolean finished;
    public boolean trophyAwarded;
    public int year;
    public java.util.List braArgDirectTeams;
    public SeasonCalendar calendar;
    public CopaSulamericana.Stage currentStage;
    public java.util.Map fixturesByRound;
    public java.util.Map groups;
    public java.lang.String name;
    public java.util.List pendingLibGroup3rdPlace;
    public java.util.List pendingLibPhase3Losers;
    public java.util.List preliminaryTeams;
    public java.util.List teams;

    public enum Stage {
        PRELIMINARY;
    }
}
