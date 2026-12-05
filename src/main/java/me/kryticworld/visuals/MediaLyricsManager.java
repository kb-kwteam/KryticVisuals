package me.kryticworld.visuals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MediaLyricsManager {
    public record LyricLine(double timeSec, String text) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "KryticVisuals-MediaPoller");
        t.setDaemon(true);
        return t;
    });

    private static volatile boolean started = false;
    private static volatile String currentTitle = "";
    private static volatile String currentArtist = "";
    private static volatile double basePositionSec = 0.0;
    private static volatile double durationSec = 0.0;
    private static volatile boolean playing = false;
    private static volatile long lastPollMs = 0L;

    private static volatile String lyricsTrackKey = "";
    private static volatile List<LyricLine> parsedLyrics = List.of();
    private static volatile boolean fetchingLyrics = false;

    private static final Pattern LRC_LINE = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?](.*)");

    public static void ensureStarted() {
        if (started) return;
        started = true;
        SCHEDULER.scheduleWithFixedDelay(MediaLyricsManager::pollWindowsMedia, 1, 2, TimeUnit.SECONDS);
    }

    private static void pollWindowsMedia() {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.MEDIA_HUD)
                && !VisualConfig.isEnabled(VisualConfig.ModuleId.LYRICS_ORBIT)) {
            return;
        }
        try {
            String psScript = String.join("; ",
                    "$ErrorActionPreference='SilentlyContinue'",
                    "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
                    "$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
                    "Function Await($WinRtTask, $ResultType) { $netTask = $asTaskGeneric.MakeGenericMethod($ResultType).Invoke($null, @($WinRtTask)); $netTask.Wait(-1) | Out-Null; $netTask.Result }",
                    "$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]",
                    "$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])",
                    "$sess = $mgr.GetCurrentSession()",
                    "if ($sess) {",
                    "  $props = Await ($sess.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])",
                    "  $pb = $sess.GetPlaybackInfo()",
                    "  $tl = $sess.GetTimelineProperties()",
                    "  $st = if ($pb.PlaybackStatus -eq 'Playing') { '1' } else { '0' }",
                    "  $pos = [int]$tl.Position.TotalSeconds",
                    "  $dur = [int]$tl.EndTime.TotalSeconds",
                    "  Write-Output ($props.Title + '|||' + $props.Artist + '|||' + $pos + '|||' + $dur + '|||' + $st)",
                    "}"
            );

            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", psScript);
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            String output = "";
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.contains("|||")) {
                        output = line.trim();
                        break;
                    }
                }
            }
            proc.waitFor(3, TimeUnit.SECONDS);

            if (output.isEmpty()) {
                playing = false;
                return;
            }
            String[] parts = output.split("\\|\\|\\|", -1);
            if (parts.length < 5) return;

            String title = parts[0].trim();
            String artist = parts[1].trim();
            double pos = parseDoubleSafe(parts[2]);
            double dur = parseDoubleSafe(parts[3]);
            boolean isPlay = "1".equals(parts[4].trim());

            currentTitle = title;
            currentArtist = artist;
            basePositionSec = pos;
            durationSec = dur;
            playing = isPlay;
            lastPollMs = System.currentTimeMillis();

            String key = artist + " - " + title;
            if (!title.isEmpty() && !key.equals(lyricsTrackKey) && !fetchingLyrics) {
                lyricsTrackKey = key;
                fetchLyricsAsync(artist, title, key);
            }
        } catch (Throwable ignored) {
        }
    }

    private static double parseDoubleSafe(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0.0; }
    }

    private static void fetchLyricsAsync(String artist, String title, String key) {
        fetchingLyrics = true;
        parsedLyrics = List.of();
        CompletableFuture.runAsync(() -> {
            try {
                String qArtist = URLEncoder.encode(artist, StandardCharsets.UTF_8);
                String qTitle = URLEncoder.encode(title, StandardCharsets.UTF_8);
                String url = "https://lrclib.net/api/get?artist_name=" + qArtist + "&track_name=" + qTitle;
                String body = httpGet(url);
                List<LyricLine> lines = extractLyricsFromJson(body, false);

                if (lines.isEmpty()) {
                    String q = URLEncoder.encode((artist + " " + title).trim(), StandardCharsets.UTF_8);
                    String searchBody = httpGet("https://lrclib.net/api/search?q=" + q);
                    lines = extractLyricsFromJson(searchBody, true);
                }

                if (key.equals(lyricsTrackKey)) {
                    parsedLyrics = lines;
                }
            } catch (Throwable ignored) {
            } finally {
                fetchingLyrics = false;
            }
        });
    }

    private static String httpGet(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", "KryticVisuals/1.0")
                .GET()
                .build();
        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return resp.statusCode() == 200 ? resp.body() : "";
    }

    private static List<LyricLine> extractLyricsFromJson(String json, boolean isArray) {
        if (json == null || json.isBlank()) return List.of();
        try {
            JsonElement el = JsonParser.parseString(json);
            JsonObject obj = null;
            if (isArray && el.isJsonArray()) {
                JsonArray arr = el.getAsJsonArray();
                if (!arr.isEmpty() && arr.get(0).isJsonObject()) obj = arr.get(0).getAsJsonObject();
            } else if (el.isJsonObject()) {
                obj = el.getAsJsonObject();
            }
            if (obj == null) return List.of();

            if (obj.has("syncedLyrics") && !obj.get("syncedLyrics").isJsonNull()) {
                String synced = obj.get("syncedLyrics").getAsString();
                List<LyricLine> out = parseLrc(synced);
                if (!out.isEmpty()) return out;
            }
            if (obj.has("plainLyrics") && !obj.get("plainLyrics").isJsonNull()) {
                String plain = obj.get("plainLyrics").getAsString();
                List<LyricLine> out = new ArrayList<>();
                double t = 0.0;
                for (String raw : plain.split("\\R")) {
                    String s = raw.trim();
                    if (!s.isEmpty()) {
                        out.add(new LyricLine(t, s));
                        t += 4.0;
                    }
                }
                return out;
            }
        } catch (Throwable ignored) {
        }
        return List.of();
    }

    private static List<LyricLine> parseLrc(String lrc) {
        List<LyricLine> out = new ArrayList<>();
        if (lrc == null) return out;
        for (String line : lrc.split("\\R")) {
            Matcher m = LRC_LINE.matcher(line.trim());
            if (m.matches()) {
                int min = Integer.parseInt(m.group(1));
                int sec = Integer.parseInt(m.group(2));
                String fracStr = m.group(3);
                double frac = 0.0;
                if (fracStr != null && !fracStr.isEmpty()) {
                    frac = Double.parseDouble("0." + fracStr);
                }
                String txt = m.group(4).trim();
                if (!txt.isEmpty()) {
                    out.add(new LyricLine(min * 60.0 + sec + frac, txt));
                }
            }
        }
        return out;
    }

    public static boolean hasTrack() { return !currentTitle.isEmpty(); }
    public static boolean isPlaying() { return playing && !currentTitle.isEmpty(); }
    public static String getCurrentTitle() { return currentTitle; }
    public static String getCurrentArtist() { return currentArtist; }
    public static double getDurationSec() { return durationSec; }

    public static double getInterpolatedPositionSec() {
        if (!playing) return basePositionSec;
        double dt = (System.currentTimeMillis() - lastPollMs) / 1000.0;
        double pos = basePositionSec + Math.max(0.0, dt);
        return durationSec > 0 ? Math.min(durationSec, pos) : pos;
    }

    public static List<String> getOrbitingLines() {
        if (!hasTrack()) return List.of();
        List<LyricLine> all = parsedLyrics;
        if (all.isEmpty()) {
            String label = currentArtist.isEmpty() ? currentTitle : (currentArtist + " - " + currentTitle);
            return List.of("♪ " + label);
        }

        double pos = getInterpolatedPositionSec();
        int active = 0;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).timeSec() <= pos + 0.3) active = i;
            else break;
        }

        List<String> out = new ArrayList<>();
        for (int offset = 0; offset < 4; offset++) {
            int idx = active + offset;
            if (idx >= 0 && idx < all.size()) {
                out.add(all.get(idx).text());
            }
        }
        return out;
    }
}
