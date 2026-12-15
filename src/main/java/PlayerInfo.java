// Classe espelho do BF26 gerada dos descritores do save (.sav).
// Nao editar a mao: regenerar com tools/bf26/generate_mirror.py.

public class PlayerInfo implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public double askingPrice;
    public int benchPositionIndex;
    public int careerAssists;
    public int careerGoals;
    public int careerInjuries;
    public int careerMatches;
    public double careerRatingSum;
    public boolean craque;
    public double currentMatchRating;
    public int energia;
    public boolean estrela;
    public boolean expelled;
    public int fieldPositionIndex;
    public int idade;
    public boolean injured;
    public int injuryGames;
    public int injurySeverity;
    public boolean listedForLoan;
    public boolean loaned;
    public int number;
    public int overall;
    public int rhythm;
    public double salary;
    public double savedMarketValue;
    public int side;
    public int suspensionGames;
    public boolean titular;
    public boolean topWorld;
    public boolean transferListed;
    public int yellowCardCount;
    public java.lang.String caracteristicas;
    public java.util.List careerHistory;
    public java.lang.String contractExpiration;
    public java.lang.String injuryReturnDate;
    public java.lang.String loanExpiration;
    public java.lang.String loanedFromTeam;
    public java.lang.String nacionalidade;
    public java.lang.String nome;
    public java.lang.String playerId;
    public java.lang.String posicao;
    public java.util.Map statsMap;
    public java.util.List trophies;

    public static class CareerHistoryEntry implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public int assists;
        public double averageRating;
        public int goals;
        public boolean loan;
        public int matches;
        public int year;
        public java.lang.String teamFileRef;
        public java.lang.String teamName;
    }

    public static class CompetitionStats implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public int assists;
        public int goals;
        public int injuries;
        public int matches;
        public double ratingSum;
        public int suspensionGames;
        public int yellowCards;
    }
}
