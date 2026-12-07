package main

import (
	"fmt"
	"strings"
	"time"

	"github.com/skip2/go-qrcode"
)

// printTerminalQRCode prints the connection URL as a QR code, sized to
// the console window and aware of its state.
//
// The window state matters: writing a huge block of text to a
// minimized console on Windows corrupts its buffer (conhost reflow)
// and crashes the server, so when the window is minimized nothing is
// printed here at all — the caller re-prints the banner and QR once
// the window is restored (see watchConsoleRestore). On a maximized or
// normal window the code is rendered to fit the measured terminal
// width AND height instead of always at full size.
func printTerminalQRCode(url string) {
	if isConsoleMinimized() {
		return
	}
	fmt.Print(renderQRCode(url))
}

// redrawQRCode re-prints just the QR code (not the whole startup
// banner) after the console window is resized, so the code on screen
// always matches the new window size. The old code stays scrolled
// above in the console history; the screen is never cleared, so
// server log lines are not erased. See watchTerminalResize.
func redrawQRCode(url string) {
	if isConsoleMinimized() {
		return
	}
	fmt.Println()
	fmt.Println(colorizeRainbow("    [QR] Console resized — QR code redrawn for the new window size:", 0.5))
	fmt.Println()
	printTerminalQRCode(url)
	fmt.Printf("\n")
	fmt.Println(colorizeRainbow(fmt.Sprintf("    Or enter: %s", url), 0.5))
	fmt.Println()
}

// watchTerminalResize calls redraw every time the console window
// changes size. It polls terminalSize() every 500 ms, the same way
// watchConsoleRestore polls the minimized state: no console-input
// reader and no signal handler, so it works the same on Windows and
// Unix and never touches stdin (the server passes stdin through to
// helper processes, so a ReadConsoleInput loop here could steal
// their input). While the window is minimized redraws are skipped —
// the banner is printed once on restore instead.
func watchTerminalResize(redraw func()) {
	width, height := terminalSize()
	for {
		time.Sleep(500 * time.Millisecond)
		w, h := terminalSize()
		if w == width && h == height {
			continue
		}
		width, height = w, h
		if isConsoleMinimized() {
			continue
		}
		redraw()
	}
}

// renderQRCode renders url as a plain black-on-white QR code sized to
// the current terminal width and height. It never contains ANSI colour
// codes: a QR code must be high contrast to scan reliably.
func renderQRCode(url string) string {
	width, height := terminalSize()
	return renderQRCodeSized(url, width, height)
}

// renderQRCodeSized renders url as a plain black-on-white QR code
// that fits in width terminal columns and height terminal rows.
//
// Full-block rendering (each module two characters wide, "██", so the
// code stays square) is used whenever it fits — it is the easiest to
// scan. On a narrower or shorter window it falls back to half-block
// rendering (each cell holds two stacked modules: "▀" top only, "▄"
// bottom only, "█" both), which is half as wide and half as tall and
// still scans.
//
// The height matters as much as the width: a default Windows console
// is wide (120 columns) but short (30 rows), and the full-block code
// for a connection URL is about 49 rows tall, so sizing by width
// alone still overflowed the window (issue #23). On a terminal too
// small for even the half-block code, it prints the URL as text
// instead of an overflowing, unscannable block.
func renderQRCodeSized(url string, width, height int) string {
	qrCode, err := qrcode.New(url, qrcode.Medium)
	if err != nil {
		return fmt.Sprintf("Error generating QR code in console: %v\n", err)
	}
	bitmap := qrCode.Bitmap()
	size := len(bitmap)
	if width <= 0 {
		width = 80
	}
	if height <= 0 {
		height = 24
	}
	const quietZone = 4
	fullWidth := (size + 2*quietZone) * 2
	fullHeight := size + 2*quietZone
	if fullWidth <= width && fullHeight <= height {
		return renderFullBlock(bitmap, quietZone)
	}
	const halfQuiet = 2
	halfWidth := size + 2*halfQuiet
	halfHeight := (size + 2*halfQuiet + 1) / 2
	if halfWidth <= width && halfHeight <= height {
		return renderHalfBlock(bitmap, halfQuiet)
	}
	return fmt.Sprintf("QR code does not fit this terminal (%d columns x %d rows).\nEnter the address manually: %s\n", width, height, url)
}

// renderFullBlock renders bitmap with one module per two characters
// ("██" black, two spaces white) and a quietZone-module white border.
func renderFullBlock(bitmap [][]bool, quietZone int) string {
	size := len(bitmap)
	var sb strings.Builder
	blankLine := strings.Repeat("  ", size+2*quietZone) + "\n"
	for i := 0; i < quietZone; i++ {
		sb.WriteString(blankLine)
	}
	for _, row := range bitmap {
		sb.WriteString(strings.Repeat("  ", quietZone))
		for _, module := range row {
			if module {
				sb.WriteString("██")
			} else {
				sb.WriteString("  ")
			}
		}
		sb.WriteString(strings.Repeat("  ", quietZone))
		sb.WriteString("\n")
	}
	for i := 0; i < quietZone; i++ {
		sb.WriteString(blankLine)
	}
	return sb.String()
}

// paddedModule reads bitmap at padded coordinates (r, c), where the
// bitmap is centred in a quiet-module white border. Out-of-range
// coordinates are white.
func paddedModule(bitmap [][]bool, quiet, r, c int) bool {
	size := len(bitmap)
	rr, cc := r-quiet, c-quiet
	if rr < 0 || rr >= size || cc < 0 || cc >= size {
		return false
	}
	return bitmap[rr][cc]
}

// renderHalfBlock renders bitmap with one character per module column
// and two module rows per line, using half-block characters. quiet is
// the white border in modules on every side.
func renderHalfBlock(bitmap [][]bool, quiet int) string {
	size := len(bitmap)
	total := size + 2*quiet
	var sb strings.Builder
	for line := 0; line*2 < total; line++ {
		topRow, bottomRow := line*2, line*2+1
		for col := 0; col < total; col++ {
			top := paddedModule(bitmap, quiet, topRow, col)
			bottom := false
			if bottomRow < total {
				bottom = paddedModule(bitmap, quiet, bottomRow, col)
			}
			switch {
			case top && bottom:
				sb.WriteString("█")
			case top:
				sb.WriteString("▀")
			case bottom:
				sb.WriteString("▄")
			default:
				sb.WriteString(" ")
			}
		}
		sb.WriteString("\n")
	}
	return sb.String()
}
