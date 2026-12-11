package app.morphe.extension.youtube.patches;
public class LoadVideoPatch {
    public interface InlinePlaybackInterface {
        void patch_blockInlinePlayback(int reason);
        void patch_unblockInlinePlayback(int reason);
    }
}
