package liarauction.client.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.PixelDrawing;
import liarauction.common.Protocol;

/**
 * 게임 결과 (#19, #79). 경매장 화면 가운데에 띄워서 결과를 보면서 채팅할 수 있게 한다.
 * <ul>
 *   <li>우승자, 순위표 (현금 + 작품 실제 가치 + 미션 보너스)</li>
 *   <li>히든 미션 성공·실패</li>
 *   <li>작품 진위 공개: 작품마다 그림, 등급, 낙찰자, 낙찰가, 실제 가치 (모두가 알아보기 쉽게 카드로)</li>
 * </ul>
 * 낙찰가와 플레이어 그림은 게임 중에 받은 {@code ROUND_END}·{@code ROUND_DRAWING}을 클라이언트가 모아 둔 것이다.
 */
public final class ResultBoard extends JPanel {

    /** {@code RESULT_PLAYER} 한 줄 */
    public record PlayerRow(int rank, String nickname, int cash, int artworkValue, int artworkCount,
            int bonus, int total, String mission, boolean missionSuccess) {

        static PlayerRow from(Message m) {
            return new PlayerRow(m.intArg(0), m.arg(1), m.intArg(2), m.intArg(3), m.intArg(4),
                    m.intArg(5), m.intArg(6), m.arg(7), m.boolArg(8));
        }
    }

    /** {@code RESULT_ARTWORK} 한 줄 (owner는 게임이 끝났을 때 가진 사람, 유찰이면 "유찰") */
    public record ArtworkRow(int round, String title, String artist, String grade, int value, String owner) {

        static ArtworkRow from(Message m) {
            return new ArtworkRow(m.intArg(0), m.arg(1), m.arg(2), m.arg(3), m.intArg(4), m.arg(5));
        }
    }

    /** 라운드의 낙찰 결과 ({@code ROUND_END}), 유찰이면 winner = {@link Protocol#NONE} */
    public record Sale(String winner, int price) {

        boolean sold() {
            return !Protocol.NONE.equals(winner);
        }
    }

    /** 결과 카드 한 장의 그림 크기 */
    static final Dimension THUMB = new Dimension(176, 132);

    private final JLabel winnerLabel;
    private final JTable rankingTable;
    private final JPanel artworkGrid = Theme.clear(new JPanel(new GridLayout(0, 4, 10, 10)));

    /**
     * @param sales    라운드 → 낙찰 결과
     * @param drawings 라운드 → 플레이어가 그린 그림 (그 라운드만)
     */
    public ResultBoard(String myName, List<PlayerRow> players, List<ArtworkRow> artworks,
            Map<Integer, Sale> sales, Map<Integer, PixelDrawing> drawings) {
        super(new BorderLayout(0, 8));
        Theme.card(this, null);
        setBorder(BorderFactory.createCompoundBorder(Theme.frameBorder(), BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        winnerLabel = new JLabel(winnerText(players), SwingConstants.CENTER);
        winnerLabel.setFont(Theme.TITLE.deriveFont(28f));
        winnerLabel.setForeground(Theme.GOLD);
        add(winnerLabel, BorderLayout.NORTH);

        rankingTable = Theme.table(new JTable(new DefaultTableModel(
                new String[] {"순위", "이름", "현금", "작품 가치", "미션 보너스", "최종"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        }));
        rankingTable.setRowHeight(26);
        DefaultTableModel ranking = (DefaultTableModel) rankingTable.getModel();
        for (PlayerRow p : players) {
            ranking.addRow(new Object[] {
                p.rank() + "위",
                p.nickname() + (p.nickname().equals(myName) ? " (나)" : ""),
                GameConfig.money(p.cash()),
                GameConfig.money(p.artworkValue()) + " (" + p.artworkCount() + "점)",
                "+" + GameConfig.money(p.bonus()),
                GameConfig.money(p.total())
            });
        }
        highlightRow(rankingTable, players.stream().map(PlayerRow::nickname).toList().indexOf(myName));

        JPanel content = Theme.clear(new WidthTrackingPanel());
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        JPanel rankingBox = Theme.clear(new JPanel(new BorderLayout()));
        rankingBox.setBorder(Theme.goldBorder("순위"));
        rankingBox.add(rankingTable.getTableHeader(), BorderLayout.NORTH);
        rankingBox.add(rankingTable, BorderLayout.CENTER);
        content.add(left(rankingBox));

        JPanel missions = Theme.clear(new JPanel());
        missions.setLayout(new BoxLayout(missions, BoxLayout.Y_AXIS));
        missions.setBorder(Theme.goldBorder("히든 미션"));
        for (PlayerRow p : players) {
            if (!p.mission().isEmpty()) {
                JLabel line = new JLabel(html(p.nickname() + ": " + p.mission())
                        .replace("</html>", (p.missionSuccess() ? "  → <b>성공</b>" : "  → 실패") + "</html>"));
                line.setFont(Theme.BODY);
                line.setForeground(p.missionSuccess() ? Theme.GOOD : Theme.TEXT_DIM);
                missions.add(line);
            }
        }
        if (missions.getComponentCount() > 0) {
            content.add(left(missions));
        }

        for (ArtworkRow a : artworks) {
            artworkGrid.add(new ArtworkCard(a, sales.get(a.round()), drawings.get(a.round()), myName));
        }
        JPanel artworkBox = Theme.clear(new JPanel(new BorderLayout()));
        artworkBox.setBorder(Theme.goldBorder("작품 진위 공개"));
        artworkBox.add(artworkGrid, BorderLayout.CENTER);
        content.add(left(artworkBox));

        JScrollPane scroll = Theme.scroll(new JScrollPane(content,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER));
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, BorderLayout.CENTER);
    }

    /** 1위가 한 명이면 "우승: 이름", 여러 명이면 "공동 1위: 이름, 이름" */
    static String winnerText(List<PlayerRow> players) {
        List<String> firsts = players.stream().filter(p -> p.rank() == 1).map(PlayerRow::nickname).toList();
        if (firsts.isEmpty()) {
            return "게임 종료";
        }
        return (firsts.size() == 1 ? "우승: " : "공동 1위: ") + String.join(", ", firsts);
    }

    /** 낙찰가 대비 실제 가치: "+211만원 이득", "-90만원 손해", "본전" */
    static String profitText(int value, int price) {
        int diff = value - price;
        if (diff == 0) {
            return "본전";
        }
        return (diff > 0 ? "+" : "") + GameConfig.money(diff) + (diff > 0 ? " 이득" : " 손해");
    }

    /** 작품 카드 수 (테스트용) */
    int artworkCount() {
        return artworkGrid.getComponentCount();
    }

    /** 작품 카드 (테스트용) */
    ArtworkCard artworkCard(int index) {
        return (ArtworkCard) artworkGrid.getComponent(index);
    }

    String winner() {
        return winnerLabel.getText();
    }

    private static JPanel left(JPanel p) {
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private static String html(String s) {
        return "<html>" + s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</html>";
    }

    /** 내 줄은 굵게 */
    private static void highlightRow(JTable table, int row) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                    boolean focus, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, value, selected, focus, r, c);
                comp.setFont(r == row ? Theme.BOLD : Theme.BODY);
                if (!selected) {
                    comp.setForeground(r == row ? Theme.GOLD_LIGHT : Theme.TEXT);
                    comp.setBackground(Theme.FIELD);
                }
                return comp;
            }
        };
        for (int c = 0; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setCellRenderer(renderer);
        }
    }

    /** 스크롤 칸 너비에 맞춰 줄어드는 판 (가로 스크롤 없이 표가 잘리지 않게) */
    private static final class WidthTrackingPanel extends JPanel implements javax.swing.Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return visible.height - 24;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /** 등급별 표시 색: 명작은 금색, 보통은 아이보리, 가짜는 붉은색 */
    static Color gradeColor(String grade) {
        return switch (grade) {
            case "명작" -> Theme.GOLD_LIGHT;
            case "가짜" -> Theme.BAD;
            default -> Theme.TEXT;
        };
    }

    /** 작품 한 점: 그림, 제목·작가, 등급, 낙찰자·낙찰가, 실제 가치 */
    static final class ArtworkCard extends JPanel {
        final List<String> lines;

        ArtworkCard(ArtworkRow artwork, Sale sale, PixelDrawing drawing, String myName) {
            super(new BorderLayout(0, 4));
            setOpaque(true);
            setBackground(Theme.FIELD);
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.GOLD_DIM),
                    BorderFactory.createEmptyBorder(6, 6, 6, 6)));

            Thumb thumb = new Thumb(ArtworkCanvas.indexOf(artwork.title(), artwork.artist()), drawing);
            add(thumb, BorderLayout.NORTH);

            String gradeHex = hex(gradeColor(artwork.grade()));
            String saleText;
            if (sale != null && sale.sold()) {
                saleText = "낙찰 " + who(sale.winner(), myName) + " · " + GameConfig.money(sale.price());
            } else {
                saleText = "유찰";
            }
            String valueText = "실제 가치 " + GameConfig.money(artwork.value());
            String profit = sale != null && sale.sold() ? profitText(artwork.value(), sale.price()) : "";
            boolean moved = sale != null && sale.sold() && !sale.winner().equals(artwork.owner());
            lines = new java.util.ArrayList<>(List.of(
                    artwork.round() + "R · " + artwork.title(), artwork.artist(), artwork.grade(), saleText, valueText));
            if (!profit.isEmpty()) {
                lines.add(profit);
            }
            if (moved) {
                lines.add("지금 보유 " + who(artwork.owner(), myName));
            }

            // 기본 창 크기의 카드 너비에 맞춘 글자 너비: 넘치는 글자는 잘리지 않고 다음 줄로
            StringBuilder html = new StringBuilder("<html><div style='width:115px'>");
            html.append("<b>").append(esc(lines.get(0))).append("</b><br>");
            html.append("<font color='").append(hex(Theme.TEXT_DIM)).append("'>").append(esc(artwork.artist()))
                    .append("</font> <font color='").append(gradeHex).append("'><b>[").append(esc(artwork.grade()))
                    .append("]</b></font><br>");
            html.append(esc(saleText)).append("<br>");
            html.append(esc(valueText));
            if (!profit.isEmpty()) {
                int diff = artwork.value() - sale.price();
                html.append("<br><font color='").append(hex(diff > 0 ? Theme.GOOD : diff < 0 ? Theme.BAD : Theme.TEXT_DIM))
                        .append("'>").append(esc(profit)).append("</font>");
            }
            if (moved) {
                html.append("<br><font color='").append(hex(Theme.GOLD)).append("'>")
                        .append(esc("지금 보유 " + who(artwork.owner(), myName))).append("</font>");
            }
            html.append("</div></html>");
            JLabel text = new JLabel(html.toString());
            text.setFont(Theme.SMALL);
            text.setForeground(Theme.TEXT);
            text.setVerticalAlignment(SwingConstants.TOP);
            add(text, BorderLayout.CENTER);
        }

        private static String who(String name, String myName) {
            return name + (name.equals(myName) ? " (나)" : "");
        }

        private static String esc(String s) {
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }

        private static String hex(Color c) {
            return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
        }
    }

    /** 작은 작품 그림 (공개 연출 없이 바로) */
    static final class Thumb extends JPanel {
        private final int artworkIndex;
        private final PixelDrawing drawing;

        Thumb(int artworkIndex, PixelDrawing drawing) {
            this.artworkIndex = artworkIndex;
            this.drawing = drawing;
            setOpaque(false);
            setPreferredSize(THUMB);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int width = Math.min(getWidth(), getHeight() * 4 / 3);
                int height = width * 3 / 4;
                g.translate((getWidth() - width) / 2, (getHeight() - height) / 2);
                g.scale(width / 240.0, height / 180.0);
                ArtworkCanvas.paintPicture(g, artworkIndex, drawing);
            } finally {
                g.dispose();
            }
        }
    }
}
