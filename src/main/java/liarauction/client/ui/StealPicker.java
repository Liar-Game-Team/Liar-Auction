package liarauction.client.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import liarauction.common.GameConfig;
import liarauction.common.Message;
import liarauction.common.Protocol;

/**
 * 뺏기 대상 고르기 (#50). 다른 사람이 가진 작품 목록에서 하나를 누르면 결투를 신청한다.
 */
public final class StealPicker extends JPanel {

    static final Dimension SIZE = new Dimension(360, 330);

    /** 뺏을 수 있는 작품 하나 */
    public record Target(String owner, int round, String title, String artist, int price) {
    }

    private final Consumer<Message> sender;
    private final JPanel list = Theme.clear(new JPanel());

    public StealPicker(Consumer<Message> sender) {
        super(new BorderLayout(0, 8));
        this.sender = sender;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        setPreferredSize(SIZE);

        JLabel title = new JLabel("<html><b>뺏기</b> · 누구의 어떤 작품을 걸까요?<br>"
                + "<font color='#9c9280'>미니게임 결투에서 이기면 가져옵니다 (1번만)</font></html>");
        title.setFont(Theme.BODY);
        title.setForeground(Theme.GOLD);
        JButton cancel = new JButton("취소");
        cancel.setFont(Theme.SMALL);
        cancel.addActionListener(e -> setVisible(false));
        JPanel bar = Theme.clear(new JPanel(new BorderLayout(8, 0)));
        bar.add(title, BorderLayout.CENTER);
        bar.add(cancel, BorderLayout.EAST);
        add(bar, BorderLayout.NORTH);

        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(list);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);
        setVisible(false);
    }

    /** 고를 수 있는 작품으로 채우고 연다 */
    public void open(List<Target> targets) {
        list.removeAll();
        if (targets.isEmpty()) {
            JLabel none = new JLabel("뺏을 수 있는 작품이 없습니다");
            none.setFont(Theme.BODY);
            none.setForeground(Theme.TEXT_DIM);
            list.add(none);
        }
        for (Target t : targets) {
            JButton b = new JButton("<html>" + esc(t.owner()) + " · " + t.round() + "R 「" + esc(t.title())
                    + "」<br><font color='#9c9280'>" + esc(t.artist()) + " · 낙찰가 " + GameConfig.money(t.price())
                    + "</font></html>");
            b.setFont(Theme.SMALL);
            b.setHorizontalAlignment(JButton.LEFT);
            b.setAlignmentX(LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            b.addActionListener(e -> {
                sender.accept(Message.of(Protocol.REQ_STEAL, t.owner(), t.round()));
                setVisible(false);
            });
            list.add(b);
            list.add(javax.swing.Box.createVerticalStrut(4));
        }
        setVisible(true);
        revalidate();
        repaint();
    }

    /** 목록 버튼 (테스트용) */
    List<JButton> buttons() {
        return java.util.Arrays.stream(list.getComponents())
                .filter(c -> c instanceof JButton).map(c -> (JButton) c).toList();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(Theme.CARD.getRed(), Theme.CARD.getGreen(), Theme.CARD.getBlue(), 240));
        g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(1.4f));
        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g.dispose();
    }
}
