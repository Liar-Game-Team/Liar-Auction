package liarauction.client.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.JToggleButton;
import liarauction.common.Message;
import liarauction.common.PixelDrawing;
import liarauction.common.Protocol;

/** 브레이크타임 동안 그림 제출과 작품 투표를 처리한다. */
final class DrawingPanel extends JPanel {
    private final CardLayout cards = new CardLayout();
    private final JPanel contents = Theme.clear(new JPanel(cards));
    private final PixelCanvas drawing = new PixelCanvas(true);
    private final JPanel candidates = Theme.clear(new JPanel(new GridLayout(0, 3, 8, 8)));
    private final Map<String, JToggleButton> candidateButtons = new LinkedHashMap<>();
    private final ButtonGroup candidateGroup = new ButtonGroup();
    private final JLabel notice = new JLabel(" ", SwingConstants.CENTER);
    private final Consumer<Message> sender;

    DrawingPanel(Consumer<Message> sender) {
        super(new BorderLayout(6, 6));
        this.sender = sender;
        Theme.card(this, "브레이크타임");
        JPanel drawPage = Theme.clear(new JPanel(new BorderLayout(6, 6)));
        drawPage.add(drawing, BorderLayout.CENTER);
        JPanel controls = Theme.clear(new JPanel(new WrapLayout()));
        for (int i = 0; i < PixelCanvas.PALETTE.size(); i++) {
            int color = i;
            BufferedImage swatch = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
            var swatchGraphics = swatch.createGraphics();
            try {
                swatchGraphics.setColor(PixelCanvas.PALETTE.get(i));
                swatchGraphics.fillRect(0, 0, 16, 16);
            } finally {
                swatchGraphics.dispose();
            }
            JButton button = new JButton(i == 0 ? "지우개" : "", new ImageIcon(swatch));
            button.setToolTipText(i == 0 ? "그림 지우기" : "색상 " + i);
            button.setPreferredSize(new Dimension(i == 0 ? 120 : 42, 40));
            button.addActionListener(event -> drawing.setSelectedColor(color));
            controls.add(button);
        }
        JButton submit = new JButton("그림 제출");
        submit.addActionListener(event -> sender.accept(Message.of(Protocol.REQ_DRAWING, drawing.drawing().pixels())));
        controls.add(submit);
        drawPage.add(controls, BorderLayout.SOUTH);
        contents.add(drawPage, "draw");
        contents.add(Theme.scroll(new JScrollPane(candidates)), "vote");
        add(contents, BorderLayout.CENTER);
        notice.setForeground(Theme.TEXT);
        add(notice, BorderLayout.SOUTH);
    }

    /** 창이 좁아 버튼이 다음 줄로 넘어가면 그만큼 높이를 잡는다 ("그림 제출"이 잘리지 않게, #95) */
    private static final class WrapLayout extends FlowLayout {
        @Override
        public Dimension preferredLayoutSize(Container target) {
            Dimension oneRow = super.preferredLayoutSize(target);
            int width = target.getParent() == null ? 0 : target.getParent().getWidth();
            if (width <= 0 || oneRow.width <= width) {
                return oneRow;
            }
            int max = width - 2 * getHgap();
            int x = 0;
            int rowHeight = 0;
            int height = getVgap();
            for (Component c : target.getComponents()) {
                Dimension d = c.getPreferredSize();
                if (x > 0 && x + d.width > max) {
                    height += rowHeight + getVgap();
                    x = 0;
                    rowHeight = 0;
                }
                x += d.width + getHgap();
                rowHeight = Math.max(rowHeight, d.height);
            }
            return new Dimension(width, height + rowHeight + getVgap());
        }
    }

    void beginDrawing() {
        drawing.setDrawing(new PixelDrawing(PixelDrawing.BLANK));
        notice.setText("60초 동안 그림을 그리고 제출하세요");
        cards.show(contents, "draw");
    }

    void beginVoting(int count) {
        candidates.removeAll();
        candidateButtons.values().forEach(candidateGroup::remove);
        candidateButtons.clear();
        candidateGroup.clearSelection();
        notice.setText(count == 0 ? "제출된 그림이 없습니다" : "경매에 올릴 그림을 선택하세요");
        cards.show(contents, "vote");
        candidates.revalidate();
        candidates.repaint();
    }

    void addCandidate(String artist, PixelDrawing image) {
        if (candidateButtons.containsKey(artist)) {
            throw new IllegalArgumentException("중복 그림: " + artist);
        }
        BufferedImage preview = new BufferedImage(112, 112, BufferedImage.TYPE_INT_RGB);
        var graphics = preview.createGraphics();
        try {
            PixelCanvas.paintDrawing(graphics, image, preview.getWidth(), preview.getHeight());
        } finally {
            graphics.dispose();
        }
        JToggleButton button = new JToggleButton(artist, new ImageIcon(preview));
        button.setHorizontalTextPosition(SwingConstants.CENTER);
        button.setVerticalTextPosition(SwingConstants.BOTTOM);
        button.setOpaque(true);
        button.setBackground(Theme.CARD);
        button.setForeground(Theme.TEXT);
        button.setBorder(BorderFactory.createLineBorder(Theme.GOLD_DIM, 2));
        button.addItemListener(event -> button.setBorder(BorderFactory.createLineBorder(
                button.isSelected() ? Theme.GOLD_LIGHT : Theme.GOLD_DIM,
                button.isSelected() ? 4 : 2)));
        button.addActionListener(event -> sender.accept(Message.of(Protocol.REQ_DRAWING_VOTE, artist)));
        candidateGroup.add(button);
        candidateButtons.put(artist, button);
        candidates.add(button);
        candidates.revalidate();
        candidates.repaint();
    }

    void removeCandidate(String artist) {
        JToggleButton button = candidateButtons.remove(artist);
        if (button != null) {
            candidateGroup.remove(button);
            candidates.remove(button);
            candidates.revalidate();
            candidates.repaint();
        }
    }

    void showNotice(String text) {
        notice.setText(text);
    }
}
