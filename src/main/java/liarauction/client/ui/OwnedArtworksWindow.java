package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import liarauction.common.GameConfig;
import liarauction.common.PixelDrawing;

/**
 * 보유 작품 창 (#77). 경매장 위에 반투명하게 떠서, 내가 가진 작품의 이름·작은 그림·낙찰가를 보여 준다.
 * 보유 목록은 클라이언트가 {@code ROUND_END}(내가 낙찰)를 보고 모은다.
 */
public final class OwnedArtworksWindow extends JPanel {

    /** 창 크기 */
    static final Dimension SIZE = new Dimension(340, 420);

    /** 내가 가진 작품 한 점 (price는 낙찰가, stolen이면 결투로 뺏어 온 작품) */
    public record Owned(int round, String title, String artist, int price, PixelDrawing drawing, boolean stolen) {

        public Owned(int round, String title, String artist, int price, PixelDrawing drawing) {
            this(round, title, artist, price, drawing, false);
        }
    }

    private final JLabel titleLabel = new JLabel();
    private final JPanel list = Theme.clear(new JPanel());
    private final List<Owned> owned = new ArrayList<>();

    public OwnedArtworksWindow() {
        super(new BorderLayout(0, 6));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        setPreferredSize(SIZE);

        titleLabel.setFont(Theme.BOLD);
        titleLabel.setForeground(Theme.GOLD);
        JButton close = new JButton("닫기");
        close.setFont(Theme.SMALL);
        close.setMargin(new java.awt.Insets(2, 12, 2, 12));
        close.addActionListener(e -> setVisible(false));
        JPanel bar = Theme.clear(new JPanel(new BorderLayout()));
        bar.add(titleLabel, BorderLayout.CENTER);
        bar.add(close, BorderLayout.EAST);
        add(bar, BorderLayout.NORTH);

        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(list,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        add(scroll, BorderLayout.CENTER);
        setVisible(false);
        refresh();
    }

    public void setOwned(List<Owned> artworks) {
        owned.clear();
        owned.addAll(artworks);
        refresh();
    }

    /** 보유 작품 (테스트용) */
    List<Owned> owned() {
        return List.copyOf(owned);
    }

    public void toggle() {
        setVisible(!isVisible());
        if (isVisible() && getParent() != null) {
            getParent().revalidate();
            getParent().repaint();
        }
    }

    private void refresh() {
        int total = owned.stream().mapToInt(Owned::price).sum();
        titleLabel.setText("보유 작품 " + owned.size() + "점 · 낙찰가 합계 " + GameConfig.money(total));
        list.removeAll();
        if (owned.isEmpty()) {
            JLabel empty = new JLabel("아직 낙찰받은 작품이 없습니다");
            empty.setFont(Theme.BODY);
            empty.setForeground(Theme.TEXT_DIM);
            list.add(empty);
        }
        for (Owned o : owned) {
            list.add(row(o));
        }
        list.revalidate();
        list.repaint();
    }

    private static JPanel row(Owned o) {
        JPanel row = Theme.clear(new JPanel(new BorderLayout(10, 0)));
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0x7A, 0x63, 0x2E, 140)),
                BorderFactory.createEmptyBorder(6, 2, 6, 2)));
        ResultBoard.Thumb thumb = new ResultBoard.Thumb(ArtworkCanvas.indexOf(o.title(), o.artist()), o.drawing());
        thumb.setPreferredSize(new Dimension(96, 72));
        row.add(thumb, BorderLayout.WEST);
        JLabel text = new JLabel("<html><b>" + esc(o.title()) + "</b><br><font color='#9c9280'>"
                + esc(o.artist()) + " · " + o.round() + "라운드</font><br>"
                + (o.stolen() ? "결투로 뺏어 옴 (낙찰가 " + GameConfig.money(o.price()) + ")"
                        : "낙찰가 " + GameConfig.money(o.price())) + "</html>");
        text.setFont(Theme.SMALL);
        text.setForeground(Theme.TEXT);
        row.add(text, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
        row.setAlignmentX(LEFT_ALIGNMENT);
        return row;
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 반투명: 뒤의 경매장이 비쳐 보인다
        g.setColor(new Color(Theme.CARD.getRed(), Theme.CARD.getGreen(), Theme.CARD.getBlue(), 200));
        g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(1.4f));
        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g.dispose();
    }
}
