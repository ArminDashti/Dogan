package store

import (
	"errors"
	"os"
	"path/filepath"
	"testing"
	"time"

	"github.com/dogan/dogan-server/internal/models"
)

func TestDeleteFrameAndDeleteAllFrames(t *testing.T) {
	dbPath := filepath.Join(t.TempDir(), "dogan.db")
	store, err := Open("file:"+filepath.ToSlash(dbPath), 7*24*time.Hour)
	if err != nil {
		t.Fatalf("Open: %v", err)
	}
	defer store.Close()

	device, err := store.UpsertDevice(models.Device{
		MACAddress: "aa:bb:cc:dd:ee:ff",
		DeviceName: "test-phone",
	})
	if err != nil {
		t.Fatalf("UpsertDevice: %v", err)
	}

	saveFrame := func(name string) models.FrameRecord {
		t.Helper()
		path := filepath.Join(t.TempDir(), name)
		if err := os.WriteFile(path, []byte{0xff, 0xd8, 0xff, 0xd9}, 0o644); err != nil {
			t.Fatalf("write frame file: %v", err)
		}
		frame := models.FrameRecord{
			DeviceID:   device.MACAddress,
			Path:       path,
			CapturedAt: time.Now().UTC(),
		}
		if err := store.SaveFrame(frame); err != nil {
			t.Fatalf("SaveFrame: %v", err)
		}
		if err := store.db.QueryRow(
			`SELECT id FROM stored_images WHERE path = ?`, path,
		).Scan(&frame.ID); err != nil {
			t.Fatalf("query saved frame id: %v", err)
		}
		return frame
	}

	remainingIDs := func() map[int64]bool {
		t.Helper()
		frames, err := store.ListFramesSince(time.Unix(0, 0), 10)
		if err != nil {
			t.Fatalf("ListFramesSince: %v", err)
		}
		ids := make(map[int64]bool, len(frames))
		for _, frame := range frames {
			ids[frame.ID] = true
		}
		return ids
	}

	first := saveFrame("a.jpg")
	second := saveFrame("b.jpg")

	deletedPath, err := store.DeleteFrame(first.ID)
	if err != nil {
		t.Fatalf("DeleteFrame: %v", err)
	}
	if deletedPath != first.Path {
		t.Fatalf("deleted path = %q, want %q", deletedPath, first.Path)
	}
	if ids := remainingIDs(); len(ids) != 1 || !ids[second.ID] {
		t.Fatalf("remaining ids = %v, want only %d", ids, second.ID)
	}
	if _, err := store.DeleteFrame(first.ID); !errors.Is(err, ErrFrameNotFound) {
		t.Fatalf("DeleteFrame again error = %v, want ErrFrameNotFound", err)
	}

	paths, err := store.DeleteAllFrames()
	if err != nil {
		t.Fatalf("DeleteAllFrames: %v", err)
	}
	if len(paths) != 1 || paths[0] != second.Path {
		t.Fatalf("flushed paths = %v, want [%q]", paths, second.Path)
	}
	if ids := remainingIDs(); len(ids) != 0 {
		t.Fatalf("remaining ids after flush = %v, want none", ids)
	}
}
