//go:build !windows

package main

import (
	"os"
	"strconv"
	"syscall"
	"unsafe"
)

type winsize struct {
	Row, Col, Xpixel, Ypixel uint16
}

// terminalSize returns the console size in columns and rows, for
// sizing the QR code to the window. It reads the real terminal size
// (ioctl TIOCGWINSZ), falls back to COLUMNS/LINES, then to 80x24.
func terminalSize() (width, height int) {
	var ws winsize
	_, _, errno := syscall.Syscall(syscall.SYS_IOCTL, os.Stdout.Fd(), uintptr(syscall.TIOCGWINSZ), uintptr(unsafe.Pointer(&ws)))
	if errno == 0 {
		if ws.Col > 0 {
			width = int(ws.Col)
		}
		if ws.Row > 0 {
			height = int(ws.Row)
		}
	}
	if width <= 0 {
		if c := os.Getenv("COLUMNS"); c != "" {
			if n, err := strconv.Atoi(c); err == nil && n > 0 {
				width = n
			}
		}
	}
	if height <= 0 {
		if l := os.Getenv("LINES"); l != "" {
			if n, err := strconv.Atoi(l); err == nil && n > 0 {
				height = n
			}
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

// terminalWidth returns the width of the console in columns.
// Kept for callers that only need the width.
func terminalWidth() int {
	width, _ := terminalSize()
	return width
}

// isConsoleMaximized reports whether the console window is maximized.
// Unix terminals have no window-state concept the server can query,
// so this is always false there; the QR size still adapts through
// terminalSize.
func isConsoleMaximized() bool {
	return false
}
