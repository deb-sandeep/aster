# Speech to text: deployment

> Format: see [Feature enhancements README](../../README.md)

In this order:

1. **Whisper's server** must run on the hub's machine, as a `launchd` service that listens only on `127.0.0.1`. It needs `--convert`, and `ffmpeg` in its path, for
   anything but WAV.
2. **Gateway 1.5.5 or later.** Older ones lose the files of forms, so `Transcribe` gets an empty request.
3. **ai-hub 1.3.0.** Its migration adds two columns, and is quick. Going back to 1.2.1 is safe as long as no gateway has the type `WHISPER`, which that version can't read.
4. **Caddy:** in each block for `/ai/v1/*`, drop the headers `Origin` and `Cookie`. Otherwise Aster's gateway refuses the WebSockets of pages from other addresses. The
   calls there use only keys and tickets, so they need neither header:

   ```
   handle_path /ai/v1/* {
       rewrite * /api/ai-hub/v1{uri}
       reverse_proxy 127.0.0.1:9000 {
           header_up -Origin
           header_up -Cookie
       }
   }
   ```

   Keep what the blocks contain already, and add only the two lines.
5. **On the hub's pages:** the gateway, its model, and a root for each application that needs speech.

Check afterwards: **Test** on the gateway, a dictation on Try it, and a `Transcribe` with a key.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-02 | First version |
