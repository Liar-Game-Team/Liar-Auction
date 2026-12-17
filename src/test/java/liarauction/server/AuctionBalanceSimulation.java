package liarauction.server;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import liarauction.common.Artwork;
import liarauction.common.GameConfig;
import liarauction.common.GameState;
import liarauction.common.Grade;
import liarauction.common.Phase;
import liarauction.common.PlayerState;
import liarauction.common.Protocol;
import liarauction.server.info.InspectionGenerator;

/** Test-only auction bots for comparing starting prices across player counts. */
public final class AuctionBalanceSimulation {

    private static final int DEFAULT_MATCHES = 250;
    private static final int BID_STEP = 10;
    private static final int CURRENT_STARTING_PRICE = 100;

    private AuctionBalanceSimulation() {
    }

    public static void main(String[] args) {
        if (args.length > 1) {
            throw new IllegalArgumentException("사용법: runBalanceSimulation [판 수]");
        }
        int matches = args.length == 0 ? DEFAULT_MATCHES : Integer.parseInt(args[0]);
        if (matches < 1) {
            throw new IllegalArgumentException("판 수는 1 이상이어야 합니다");
        }

        int[] startingPrices = {
            CURRENT_STARTING_PRICE - 50,
            CURRENT_STARTING_PRICE,
            CURRENT_STARTING_PRICE + 50
        };
        System.out.println("players,starting_price,matches,average_sale_price,unsold_rate,average_score_gap");
        for (int players = GameConfig.MIN_PLAYERS; players <= GameConfig.MAX_PLAYERS; players++) {
            for (int startingPrice : startingPrices) {
                Summary summary = simulate(players, startingPrice, matches);
                System.out.printf(Locale.ROOT, "%d,%d,%d,%.1f,%.1f%%,%.1f%n",
                        players, startingPrice, matches, summary.averageSalePrice(),
                        summary.unsoldRate() * 100, summary.averageScoreGap());
            }
        }
    }

    private static Summary simulate(int playerCount, int startingPrice, int matches) {
        long salePriceSum = 0;
        long soldCount = 0;
        long unsoldCount = 0;
        long auctionCount = 0;
        long scoreGapSum = 0;

        for (int match = 0; match < matches; match++) {
            MatchResult result = playMatch(playerCount, startingPrice, match);
            salePriceSum += result.salePriceSum();
            soldCount += result.soldCount();
            unsoldCount += result.unsoldCount();
            auctionCount += result.auctionCount();
            scoreGapSum += result.scoreGap();
        }

        double averageSalePrice = soldCount == 0 ? 0 : (double) salePriceSum / soldCount;
        return new Summary(averageSalePrice, (double) unsoldCount / auctionCount,
                (double) scoreGapSum / matches);
    }

    private static MatchResult playMatch(int playerCount, int startingPrice, int match) {
        int rounds = GameConfig.roundsFor(playerCount);
        Random random = new Random(0x5EEDL + (long) playerCount * 100_000 + match);
        List<Artwork> deck = ArtworkDeckFactory.createDeck(rounds, random);
        GameState game = new GameState();
        List<PlayerState> players = new ArrayList<>();
        for (int i = 1; i <= playerCount; i++) {
            players.add(game.addPlayer("bot" + i));
        }
        game.setDeck(deck);
        double[] riskFactors = new double[playerCount];
        for (int i = 0; i < riskFactors.length; i++) {
            riskFactors[i] = 0.8 + random.nextDouble() * 0.4;
        }

        long salePriceSum = 0;
        int soldCount = 0;
        int unsoldCount = 0;
        SimulationListener listener = new SimulationListener();
        try (AuctionBidManager manager =
                new AuctionBidManager(game, Duration.ofDays(1), listener)) {
            for (Artwork artwork : deck) {
                game.startNextRound();
                game.setPhase(Phase.AUCTION);
                Grade rumor = new InspectionGenerator(random).generate(artwork, false).claimedGrade();
                int expectedValue = expectedValue(deck, rumor);
                int[] willingness = new int[playerCount];
                for (int i = 0; i < playerCount; i++) {
                    willingness[i] = (int) (expectedValue * riskFactors[i] / BID_STEP) * BID_STEP;
                }

                manager.openAuction(artwork, startingPrice);
                listener.resetAuction();
                String leader = Protocol.NONE;
                int currentPrice = startingPrice;
                while (true) {
                    boolean bidPlaced = false;
                    for (int i = 0; i < playerCount; i++) {
                        PlayerState bidder = players.get(i);
                        int nextPrice = currentPrice + BID_STEP;
                        if (!bidder.nickname().equals(leader)
                                && nextPrice <= willingness[i]
                                && bidder.canAfford(nextPrice)) {
                            if (!manager.placeBid(bidder.nickname(), BID_STEP)) {
                                throw new IllegalStateException("시뮬레이션 봇 입찰이 거부되었습니다");
                            }
                            leader = bidder.nickname();
                            currentPrice = nextPrice;
                            bidPlaced = true;
                            break;
                        }
                    }
                    if (!bidPlaced) {
                        break;
                    }
                }
                manager.closeAuction();
                if (Protocol.NONE.equals(listener.winner())) {
                    unsoldCount++;
                } else {
                    soldCount++;
                    salePriceSum += listener.price();
                }
            }
        }
        game.finish();
        int minimumScore = Integer.MAX_VALUE;
        int maximumScore = Integer.MIN_VALUE;
        for (PlayerState player : players) {
            int score = player.totalAssets();
            minimumScore = Math.min(minimumScore, score);
            maximumScore = Math.max(maximumScore, score);
        }
        return new MatchResult(salePriceSum, soldCount, unsoldCount, rounds, maximumScore - minimumScore);
    }

    private static int expectedValue(List<Artwork> deck, Grade rumor) {
        double weightedValue = 0;
        double probability = 0;
        for (Grade actual : Grade.values()) {
            long count = deck.stream().filter(artwork -> artwork.grade() == actual).count();
            double prior = (double) count / deck.size();
            double likelihood = actual == rumor
                    ? InspectionGenerator.RUMOR_ACCURACY
                    : (1 - InspectionGenerator.RUMOR_ACCURACY) / (Grade.values().length - 1);
            probability += prior * likelihood;
            weightedValue += prior * likelihood * (actual.minValue() + actual.maxValue()) / 2.0;
        }
        return (int) Math.round(weightedValue / probability);
    }

    private record MatchResult(long salePriceSum, int soldCount, int unsoldCount, int auctionCount, int scoreGap) {
    }

    private record Summary(double averageSalePrice, double unsoldRate, double averageScoreGap) {
    }

    private static final class SimulationListener implements AuctionBidManager.Listener {
        private String winner = Protocol.NONE;
        private int price;

        void resetAuction() {
            winner = Protocol.NONE;
            price = 0;
        }

        String winner() {
            return winner;
        }

        int price() {
            return price;
        }

        @Override
        public void onAuctionStarted(String title, String artist, int startingPrice) {
        }

        @Override
        public void onBidUpdated(String highestBidder, int currentPrice) {
        }

        @Override
        public void onBidRejected(String nickname, String reason) {
            throw new IllegalStateException("봇 입찰 거부: " + reason);
        }

        @Override
        public void onAuctionEnded(String winner, int price) {
            this.winner = winner;
            this.price = price;
        }

        @Override
        public void onCashChanged(String nickname, int cash) {
        }

        @Override
        public void onOpponentLeft(String nickname) {
        }

        @Override
        public void onGameFinished() {
        }
    }
}
