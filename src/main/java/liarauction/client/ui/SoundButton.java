package liarauction.client.ui;

import java.awt.Dimension;
import javax.swing.JButton;

/** 소리 켜기·끄기 (#98, #114). 효과음과 배경음악을 같이 끄고, 다른 화면의 버튼과 모양을 맞춘다 */
final class SoundButton extends JButton {

    SoundButton(Sounds sounds) {
        setPreferredSize(new Dimension(40, 28));
        addActionListener(e -> sounds.setMuted(!sounds.isMuted()));
        sounds.addMuteListener(this::showMuted);
        showMuted(sounds.isMuted());
    }

    private void showMuted(boolean muted) {
        setIcon(muted ? ItemIcons.SOUND_OFF : ItemIcons.SOUND_ON);
        setToolTipText(muted ? "소리 켜기" : "소리 끄기");
    }
}
