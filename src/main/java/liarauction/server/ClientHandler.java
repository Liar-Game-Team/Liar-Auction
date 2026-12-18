package liarauction.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import liarauction.common.Message;
import liarauction.common.Protocol;

/**
 * 클라이언트 한 명을 맡는 스레드. 받은 줄을 {@link Message}로 바꿔 {@link Lobby}에 넘긴다.
 * 방에 들어가 있으면 {@link Lobby}가 그 {@link GameRoom}으로 다시 넘긴다.
 */
public final class ClientHandler implements Runnable {

    private final Socket socket;
    private final Lobby lobby;
    private final BufferedReader in;
    private final PrintWriter out;
    /** 로그인 전에는 null */
    private volatile String nickname;
    /** 들어가 있는 방, 방 목록 화면이면 null */
    private volatile GameRoom room;
    /** 마지막으로 보낸 방 목록의 순서 번호 */
    private long sentRoomList;

    ClientHandler(Socket socket, Lobby lobby) throws IOException {
        this.socket = socket;
        this.lobby = lobby;
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new PrintWriter(new BufferedWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)), true);
    }

    /** 모든 접속에 PING을 보내는 타이머 하나 */
    private static final java.util.concurrent.ScheduledExecutorService PINGER =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "ping");
                t.setDaemon(true);
                return t;
            });

    @Override
    public void run() {
        java.util.concurrent.ScheduledFuture<?> ping = PINGER.scheduleAtFixedRate(() -> send(Message.of(Protocol.PING)),
                Protocol.PING_SECONDS, Protocol.PING_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        try {
            // 랜선이 빠지면 readLine이 끝나지 않으므로, 한동안 아무것도 안 오면 끊긴 것으로 본다 (#114)
            socket.setSoTimeout(Protocol.TIMEOUT_SECONDS * 1000);
            String line;
            while ((line = in.readLine()) != null) {
                Message msg;
                try {
                    msg = Message.parse(line);
                } catch (IllegalArgumentException e) {
                    send(Message.of(Protocol.ERROR, e.getMessage()));
                    continue;
                }
                if (Protocol.PING.equals(msg.command())) {
                    continue;
                }
                lobby.handle(this, msg);
            }
        } catch (IOException e) {
            // 접속 끊김
        } finally {
            ping.cancel(false);
            AuctionServer.log("접속 종료: " + (nickname != null ? nickname : socket.getRemoteSocketAddress()));
            lobby.disconnect(this);
            close();
        }
    }

    /** 메시지 전송. 여러 스레드에서 불러도 줄이 섞이지 않게 동기화한다. */
    public synchronized void send(Message msg) {
        out.println(msg.encode());
    }

    /** 방 목록 전송. 이미 더 새 목록을 보냈으면 보내지 않는다 (#102) */
    synchronized void sendRoomList(Lobby.RoomList list) {
        if (list.version() > sentRoomList) {
            sentRoomList = list.version();
            send(list.message());
        }
    }

    public String nickname() {
        return nickname;
    }

    void setNickname(String nickname) {
        this.nickname = nickname;
    }

    /** 들어가 있는 방, 방 목록 화면이면 null */
    public GameRoom room() {
        return room;
    }

    void setRoom(GameRoom room) {
        this.room = room;
    }

    public boolean isLoggedIn() {
        return nickname != null;
    }

    void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // 무시
        }
    }
}
