package liarauction.server.auction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import liarauction.common.PixelDrawing;
import org.junit.jupiter.api.Test;

class DrawingVoteTest {
    private static final PixelDrawing ALICE = new PixelDrawing("1" + "0".repeat(255));
    private static final PixelDrawing BOB = new PixelDrawing("2" + "0".repeat(255));

    @Test
    void tiedVotesAreRepeatedOnceAndMaySelectEitherTiedArtwork() {
        DrawingVote vote = new DrawingVote(new Random(5));
        vote.submit("alice", ALICE);
        vote.submit("bob", BOB);
        vote.beginVoting();
        vote.vote("alice", "alice");
        vote.vote("bob", "bob");
        assertTrue(vote.finishVoting().revote());
        assertEquals(2, vote.beginVoting().size());
        vote.vote("alice", "alice");
        vote.vote("bob", "bob");
        DrawingVote.Result result = vote.finishVoting();
        assertFalse(result.revote());
        assertTrue(result.selection().artist().equals("alice") || result.selection().artist().equals("bob"));
    }

    @Test
    void absentVotesKeepTheOriginalDeckAndDeparturesRemoveVotesAndArtworks() {
        DrawingVote vote = new DrawingVote(new Random(1));
        vote.submit("alice", ALICE);
        vote.submit("bob", BOB);
        vote.beginVoting();
        vote.vote("alice", "bob");
        vote.removePlayer("bob");
        assertNull(vote.finishVoting().selection());
        assertThrows(IllegalArgumentException.class, () -> vote.vote("alice", "bob"));
    }

    @Test
    void voteFromRemainingArtistStillSelectsTheirDrawingAfterAnotherArtistLeaves() {
        DrawingVote vote = new DrawingVote(new Random(1));
        vote.submit("alice", ALICE);
        vote.submit("bob", BOB);
        vote.beginVoting();
        vote.vote("bob", "bob");
        vote.removePlayer("alice");

        DrawingVote.Result result = vote.finishVoting();
        assertFalse(result.revote());
        assertEquals("bob", result.selection().artist());
        assertEquals(1, vote.submittedCount());
    }

    @Test
    void rejectsMalformedBlankAndLateDrawings() {
        assertThrows(IllegalArgumentException.class, () -> new PixelDrawing("bad"));
        assertThrows(IllegalArgumentException.class, () -> new PixelDrawing("7".repeat(256)));
        DrawingVote vote = new DrawingVote(new Random(1));
        assertThrows(IllegalArgumentException.class, () -> vote.submit("alice", new PixelDrawing(PixelDrawing.BLANK)));
        vote.submit("alice", ALICE);
        vote.beginVoting();
        assertThrows(IllegalStateException.class, () -> vote.submit("bob", BOB));
    }

    @Test
    void tracksSubmittedDrawingsAndRemovesDepartedArtists() {
        DrawingVote vote = new DrawingVote(new Random(1));
        assertEquals(0, vote.submittedCount());
        vote.submit("alice", ALICE);
        vote.submit("bob", BOB);
        assertEquals(2, vote.submittedCount());
        vote.removePlayer("bob");
        assertEquals(1, vote.submittedCount());
    }
}
