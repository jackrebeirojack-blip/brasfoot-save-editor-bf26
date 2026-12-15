// Classe espelho do BF26 gerada dos descritores do save (.sav).
// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.

public class Fixture implements java.io.Serializable {
    private static final long serialVersionUID = -6231894600309823574L;
    public int attendance;
    public int awayChances;
    public int awayGoals;
    public int awayPassErrors;
    public int awayPenaltyGoals;
    public int awayPossession;
    public int awayShotsOnTarget;
    public int awayTackles;
    public boolean hasPenalties;
    public int homeChances;
    public int homeGoals;
    public int homePassErrors;
    public int homePenaltyGoals;
    public int homePossession;
    public int homeShotsOnTarget;
    public int homeTackles;
    public boolean isPlayoff;
    public boolean knockout;
    public int leg;
    public boolean neutralField;
    public boolean played;
    public int round;
    public boolean singleMatch;
    public Team away;
    public java.util.List awayLineup;
    public java.lang.String competitionId;
    public java.time.LocalDate date;
    public java.lang.String groupName;
    public Team home;
    public java.util.List homeLineup;
    public java.util.List matchEvents;
    public java.lang.String playoffType;
    public java.lang.String serie;
    public java.lang.String stadiumName;

    public static class MatchEventData implements java.io.Serializable {
        private static final long serialVersionUID = 737862866047281752L;
        public boolean isHome;
        public int minute;
        public java.lang.String description;
        public java.lang.String type;
    }

    public static class PlayerPerformance implements java.io.Serializable {
        private static final long serialVersionUID = -8795481359491027591L;
        public boolean isStarter;
        public double rating;
        public boolean substituted;
        public java.lang.String name;
        public java.lang.String playerId;
        public java.lang.String position;
    }
}
