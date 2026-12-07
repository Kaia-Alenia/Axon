package main

import (
	"strings"
	"testing"
)

const testQRURL = "http://192.168.1.15:8080/?token=<redacted>&udp=8081"

// Issue #12: the terminal QR code must be plain black-on-white (no ANSI
// colour codes) and large enough to scan.
func TestRenderQRCodeIsPlainBlackOnWhite(t *testing.T) {
	// Wide and tall terminal: full-block rendering, the easiest to scan.
	out := renderQRCodeSized(testQRURL, 120, 60)
	if out == "" {
		t.Fatal("renderQRCode returned an empty string")
	}
	if strings.Contains(out, "\x1b[") {
		t.Fatalf("QR code must not contain ANSI colour codes, got:\n%s", out)
	}
	lines := strings.Split(strings.TrimRight(out, "\n"), "\n")
	if len(lines) < 30 {
		t.Fatalf("QR code looks too small: only %d lines, want at least 30", len(lines))
	}
	// Every line must consist only of black modules, spaces and the
	// quiet zone — nothing else.
	for _, line := range lines {
		for _, r := range line {
			if r != '█' && r != ' ' {
				t.Fatalf("unexpected character %q in QR output", r)
			}
		}
	}
	if !strings.Contains(out, "██") {
		t.Fatal("QR code contains no black modules")
	}
	// The quiet zone: the first and last lines must be entirely blank.
	if strings.TrimSpace(lines[0]) != "" || strings.TrimSpace(lines[len(lines)-1]) != "" {
		t.Fatal("QR code is missing a blank quiet zone at the top/bottom")
	}
}

// A narrow terminal gets the compact half-block rendering instead of
// an overflowing full-block one, still plain black-on-white.
func TestRenderQRCodeFitsNarrowTerminal(t *testing.T) {
	out := renderQRCodeSized(testQRURL, 60, 60)
	if strings.Contains(out, "\x1b[") {
		t.Fatalf("QR code must not contain ANSI colour codes, got:\n%s", out)
	}
	lines := strings.Split(strings.TrimRight(out, "\n"), "\n")
	for _, line := range lines {
		if len([]rune(line)) > 60 {
			t.Fatalf("QR line is %d columns wide, exceeds terminal width 60: %q", len([]rune(line)), line)
		}
		for _, r := range line {
			if r != '█' && r != '▀' && r != '▄' && r != ' ' {
				t.Fatalf("unexpected character %q in half-block QR output", r)
			}
		}
	}
	if !strings.Contains(out, "█") {
		t.Fatal("half-block QR code contains no black modules")
	}
}

// Issue #23: a wide but SHORT terminal (a default Windows console is
// 120 columns but only 30 rows) must also get the compact half-block
// rendering. Sizing by width alone picked the full-block code, about
// 49 rows tall, which overflowed the window and forced the user to go
// fullscreen or resize to see the QR.
func TestRenderQRCodeHeightLimitedFallsBackToHalfBlock(t *testing.T) {
	out := renderQRCodeSized(testQRURL, 120, 30)
	if strings.Contains(out, testQRURL) {
		t.Fatalf("short-terminal QR must render a code, not fall back to the URL text, got:\n%s", out)
	}
	lines := strings.Split(strings.TrimRight(out, "\n"), "\n")
	if len(lines) > 30 {
		t.Fatalf("QR code is %d lines tall, exceeds terminal height 30", len(lines))
	}
	for _, line := range lines {
		if len([]rune(line)) > 120 {
			t.Fatalf("QR line is %d columns wide, exceeds terminal width 120: %q", len([]rune(line)), line)
		}
		for _, r := range line {
			if r != '█' && r != '▀' && r != '▄' && r != ' ' {
				t.Fatalf("unexpected character %q in half-block QR output", r)
			}
		}
	}
	// Half-block rendering uses the half-block glyphs; a full-block
	// code would be 45+ lines tall here and must not be picked.
	if !strings.Contains(out, "▀") && !strings.Contains(out, "▄") {
		t.Fatal("height-limited QR code should use half-block rendering, got no half-block glyphs")
	}
}

// A terminal too short for even the half-block code prints the URL as
// text instead of an overflowing block.
func TestRenderQRCodeTooShortFallsBackToURL(t *testing.T) {
	out := renderQRCodeSized(testQRURL, 120, 10)
	if !strings.Contains(out, testQRURL) {
		t.Fatalf("short-terminal fallback must print the URL, got:\n%s", out)
	}
}

// A terminal too narrow for any readable QR prints the URL as text
// instead of an overflowing block.
func TestRenderQRCodeTooNarrowFallsBackToURL(t *testing.T) {
	out := renderQRCodeSized(testQRURL, 20, 60)
	if !strings.Contains(out, testQRURL) {
		t.Fatalf("narrow-terminal fallback must print the URL, got:\n%s", out)
	}
}

// Zero height falls back to the 24-row default, so a wide window of
// unknown height still gets the half-block code instead of the
// 45-row full-block one.
func TestRenderQRCodeZeroHeightDefaults(t *testing.T) {
	out := renderQRCodeSized(testQRURL, 120, 0)
	if strings.Contains(out, testQRURL) {
		t.Fatalf("zero-height QR must render a code, not fall back to the URL text, got:\n%s", out)
	}
	lines := strings.Split(strings.TrimRight(out, "\n"), "\n")
	if len(lines) > 24 {
		t.Fatalf("QR code is %d lines tall, exceeds default height 24", len(lines))
	}
}
