//go:build windows

package main

import (
	"golang.org/x/sys/windows"
)

var procIsZoomed = user32Dll.NewProc("IsZoomed")

// terminalSize returns the VISIBLE console window size in columns and
// rows, for sizing the QR code to the window.
//
// It reads the Window rectangle from GetConsoleScreenBufferInfo, not
// the screen buffer size: the buffer (Size.X/Size.Y) can be wider and
// taller than the window itself, so sizing the QR to the buffer made
// it overflow the visible window (issue #23). It falls back to the
// buffer size when the window rectangle is empty, then to 80x24.
func terminalSize() (width, height int) {
	var info windows.ConsoleScreenBufferInfo
	if err := windows.GetConsoleScreenBufferInfo(windows.Stdout, &info); err == nil {
		if w := int(info.Window.Right) - int(info.Window.Left) + 1; w > 0 {
			width = w
		} else if info.Size.X > 0 {
			width = int(info.Size.X)
		}
		if h := int(info.Window.Bottom) - int(info.Window.Top) + 1; h > 0 {
			height = h
		} else if info.Size.Y > 0 {
			height = int(info.Size.Y)
		}
	}
	if width <= 0 {
		width = 80
	}
	if height <= 0 {
		height = 24
	}
	return width, height
}

// terminalWidth returns the visible console window width in columns.
// Kept for callers that only need the width.
func terminalWidth() int {
	width, _ := terminalSize()
	return width
}

// isConsoleMaximized reports whether the console window is maximized
// (IsZoomed on its window handle).
func isConsoleMaximized() bool {
	hwnd, _, _ := procGetConsoleWindow.Call()
	if hwnd == 0 {
		return false
	}
	res, _, _ := procIsZoomed.Call(hwnd)
	return res != 0
}
