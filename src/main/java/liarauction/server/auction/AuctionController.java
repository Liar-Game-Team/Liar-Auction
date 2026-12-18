package liarauction.server.auction;

import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import liarauction.common.Artwork;
import liarauction.common.ArtworkCatalog;
import liarauction.common.GameConfig;
import liarauction.common.GameState;
import liarauction.common.Grade;
import liarauction.common.Message;
import liarauction.common.Phase;
import liarauction.common.PixelDrawing;
import liarauction.common.PlayerState;
import liarauction.common.Protocol;
import liarauction.server.ArtworkDeckFactory;
import liarauction.server.AuctionBidManager;
import liarauction.server.AuctionTiming;
import liarauction.server.GameRoom;
import liarauction.server.RoundPhaseTimer;

/**
 * 파트 A: 경매 진행 (작품 덱 생성, 라운드 단계 타이머, 실시간 입찰 판정, 낙찰/유찰).
 *
 * <p>{@link GameRoom}이 요청을 전달하고, 타이머 콜백은 방 lock을 사용해 상태와 메시지를 갱신한다.
 *
 * <p>파트 B로 넘기는 연결 지점
 * <ol>
 *   <li>라운드 시작 → {@code room.info().onRoundStart(artwork)}</li>
 *   <li>소문 단계 → {@code room.info().onRumorPhase(artwork)}</li>
 *   <li>게임 종료 → {@code room.info().onGameOver()}</li>
 * </ol>
 */
public final class AuctionController {

    private static final int PLAYER_ARTWORK_ID = ArtworkCatalog.PLAYER_ARTWORK_ID;

    private final GameRoom room;
    private final AuctionTiming timing;
    /** 클라이언트·입찰 스레드도 읽으므로 volatile. 읽을 때는 지역 변수에 한 번만 담는다. */
    private volatile RoundPhaseTimer roundTimer;
    private volatile AuctionBidManager bidManager;
    private DrawingVote drawingVote;
    private DrawingVote.Selection selectedDrawing;

    public AuctionController(GameRoom room) {
        this(room, AuctionTiming.defaults());
    }

    public AuctionController(GameRoom room, AuctionTiming timing) {
        this.room = Objects.requireNonNull(room, "room");
        this.timing = Objects.requireNonNull(timing, "timing");
    }

    /** 두 명이 모여 게임이 시작됐을 때 (GAME_START 전송 직후) */
    public void onGameStart() {
        drawingVote = null;
        selectedDrawing = null;
        GameState game = room.state();
        game.setDeck(ArtworkDeckFactory.createDeck(GameConfig.roundsFor(game.players().size())));
        bidManager = new AuctionBidManager(game, timing.bidIdle(), new AuctionBidManager.Listener() {
            @Override
            public void onAuctionStarted(String title, String artist, int startingPrice) {
            }

            @Override
            public void onBidUpdated(String highestBidder, int currentPrice) {
                room.broadcast(Message.of(Protocol.UPDATE_BID, highestBidder, currentPrice));
            }

            @Override
            public void onBidRejected(String nickname, String reason) {
                room.sendTo(nickname, Message.of(Protocol.BID_REJECT, reason));
            }

            @Override
            public void onAuctionEnded(String winner, int price) {
                synchronized (room) {
                    room.broadcast(Message.of(Protocol.ROUND_END, winner, price));
                }
                RoundPhaseTimer timer = roundTimer;
                if (timer != null) {
                    timer.requestAuctionClose();
                }
            }

            @Override
            public void onCashChanged(String nickname, int cash) {
                // 다른 사람의 현금은 게임 중에 볼 수 없다 (#58): 본인에게만
                room.sendTo(nickname, Message.of(Protocol.UPDATE_CASH, nickname, cash));
            }

            @Override
            public void onOpponentLeft(String nickname) {
                room.broadcast(Message.of(Protocol.PLAYER_LEFT, nickname));
            }

            @Override
            public void onGameFinished() {
            }
        });
        roundTimer = new RoundPhaseTimer(game, timing, new RoundPhaseTimer.Listener() {
            @Override
            public void onRoundStarted(int round, String title, String artist) {
                synchronized (room) {
                    room.broadcast(Message.of(
                            Protocol.START_ROUND, round, title, artist, GameConfig.STARTING_PRICE));
                    if (selectedDrawing != null && game.currentArtwork().id() == PLAYER_ARTWORK_ID) {
                        room.broadcast(Message.of(Protocol.ROUND_DRAWING, round, selectedDrawing.drawing().pixels()));
                    }
                    room.info().onRoundStart(game.currentArtwork());
                }
            }

            @Override
            public void onPhaseChanged(Phase phase, int secondsRemaining) {
                // 입찰 lock → 방 lock 순서로 통일한다 (#44).
                // 방 lock 안에서 openAuction을 부르면 입찰 스레드와 lock 순서가 엇갈려 교착 상태가 된다.
                if (phase == Phase.AUCTION) {
                    bidManager.openAuction(game.currentArtwork(), GameConfig.STARTING_PRICE);
                }
                synchronized (room) {
                    room.broadcast(Message.of(Protocol.PHASE, phase.name(), secondsRemaining));
                    if (phase == Phase.RUMOR) {
                        room.info().onRumorPhase(game.currentArtwork());
                    } else if (phase == Phase.BREAK_TIME) {
                        drawingVote = new DrawingVote(new Random());
                        room.info().assignMissions();
                    } else if (phase == Phase.BREAK_VOTE) {
                        Map<String, PixelDrawing> candidates = drawingVote.beginVoting();
                        room.broadcast(Message.of(Protocol.DRAWING_VOTE_START, candidates.size()));
                        candidates.forEach((name, drawing) ->
                                room.broadcast(Message.of(Protocol.DRAWING_CANDIDATE, name, drawing.pixels())));
                    }
                }
            }

            @Override
            public void onTimeRemaining(int secondsRemaining) {
                synchronized (room) {
                    room.broadcast(Message.of(Protocol.PHASE, game.phase().name(), secondsRemaining));
                }
            }

            @Override
            public void onAuctionClosed(Artwork artwork) {
                bidManager.closeAuction();
            }

            @Override
            public boolean onBreakTimeFinished() {
                synchronized (room) {
                    if (drawingVote != null && drawingVote.submittedCount() > 0) {
                        return false;
                    }
                    selectedDrawing = null;
                    room.broadcast(Message.of(Protocol.DRAWING_RESULT,
                            "제출된 그림이 없어 투표를 건너뜁니다."));
                    return true;
                }
            }

            @Override
            public boolean onBreakVotingFinished() {
                synchronized (room) {
                    DrawingVote.Result result = drawingVote.finishVoting();
                    if (result.revote()) {
                        room.broadcast(Message.of(Protocol.DRAWING_RESULT, "동점입니다. 다시 투표합니다."));
                        return true;
                    }
                    selectedDrawing = result.selection();
                    if (selectedDrawing == null) {
                        room.broadcast(Message.of(Protocol.DRAWING_RESULT, "투표가 없어 기존 작품으로 진행합니다."));
                    } else {
                        Artwork drawing = new Artwork(PLAYER_ARTWORK_ID, "플레이어의 그림", selectedDrawing.artist(),
                                Grade.NORMAL, drawingValue(selectedDrawing.drawing()));
                        game.replaceNextArtwork(drawing);
                        room.broadcast(Message.of(Protocol.DRAWING_RESULT,
                                selectedDrawing.artist() + " 님의 그림이 경매에 선정되었습니다."));
                    }
                    return false;
                }
            }

            @Override
            public void onGameFinished() {
                synchronized (room) {
                    room.info().onGameOver();
                }
                AuctionBidManager manager = bidManager;
                if (manager != null) {
                    manager.close();
                }
                // 결과를 보낸 뒤 같은 사람들로 방 대기 상태로 돌아간다 (#45)
                room.returnToWaitingRoom();
            }
        });
        roundTimer.start();
    }

    /** {@code REQ_BID|increment} */
    public void onBid(PlayerState player, int increment) {
        AuctionBidManager manager = bidManager;
        if (player == null || manager == null) {
            throw new IllegalStateException("입찰할 수 있는 게임이 없습니다");
        }
        manager.placeBid(player.nickname(), increment);
    }

    /** 방 lock 안에서 호출한다. */
    public void onDrawing(PlayerState player, String pixels) {
        if (player == null || room.state().phase() != Phase.BREAK_TIME || drawingVote == null) {
            throw new IllegalStateException("그림 제출 시간이 아닙니다");
        }
        drawingVote.submit(player.nickname(), new PixelDrawing(pixels));
        room.sendTo(player.nickname(), Message.of(Protocol.DRAWING_RESULT, "그림을 제출했습니다."));
        requestBreakVoteWhenEveryoneSubmitted();
    }

    /** 방 lock 안에서 호출한다. */
    public void onDrawingVote(PlayerState player, String artist) {
        if (player == null || room.state().phase() != Phase.BREAK_VOTE || drawingVote == null) {
            throw new IllegalStateException("그림 투표 시간이 아닙니다");
        }
        drawingVote.vote(player.nickname(), artist);
        room.sendTo(player.nickname(), Message.of(Protocol.DRAWING_RESULT, artist + " 님의 그림에 투표했습니다."));
        // 모두 투표하면 30초를 기다리지 않는다 (#114)
        if (drawingVote.voteCount() >= room.state().players().size()) {
            RoundPhaseTimer timer = roundTimer;
            if (timer != null) {
                timer.requestBreakVoteFinish();
            }
        }
    }

    /** 퇴장한 플레이어의 입찰·그림·투표를 제거한다. */
    public void onPlayerLeft(String nickname) {
        AuctionBidManager manager = bidManager;
        if (manager != null) {
            manager.playerLeft(nickname);
        }
        synchronized (room) {
            if (drawingVote != null) {
                drawingVote.removePlayer(nickname);
                requestBreakVoteWhenEveryoneSubmitted();
            }
        }
    }

    private void requestBreakVoteWhenEveryoneSubmitted() {
        if (room.state().phase() != Phase.BREAK_TIME || drawingVote == null) {
            return;
        }
        int playerCount = room.state().players().size();
        if (playerCount > 0 && drawingVote.submittedCount() == playerCount) {
            RoundPhaseTimer timer = roundTimer;
            if (timer != null) {
                timer.requestBreakTimeFinish();
            }
        }
    }

    private static int drawingValue(PixelDrawing drawing) {
        int base = 150 + drawing.paintedPixels() * 100 / (PixelDrawing.SIZE * PixelDrawing.SIZE);
        int variation = ThreadLocalRandom.current().nextInt(-10, 11);
        return Math.max(Grade.NORMAL.minValue(), Math.min(Grade.NORMAL.maxValue(), base + variation));
    }

    /** 상대가 나가서 게임이 중단됐을 때. 타이머를 멈춘다. */
    public void onGameStopped() {
        if (roundTimer != null) {
            roundTimer.close();
            roundTimer = null;
        }
        if (bidManager != null) {
            bidManager.close();
            bidManager = null;
        }
    }
}
