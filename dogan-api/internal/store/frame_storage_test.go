package store

import (
	"encoding/base64"
	"os"
	"path/filepath"
	"testing"
	"time"
)

func TestPersistFrameImageRoundTrip(t *testing.T) {
	dir := t.TempDir()
	jpeg := []byte{0xff, 0xd8, 0xff, 0xd9}
	encoded := base64.StdEncoding.EncodeToString(jpeg)
	path, err := PersistFrameImage(dir, "unit-test", time.Unix(0, 0).UTC(), encoded)
	if err != nil {
		t.Fatalf("persist: %v", err)
	}
	if !filepath.IsAbs(path) {
		path = filepath.Join(dir, filepath.Base(path))
	}
	data, err := os.ReadFile(path)
	if err != nil {
		t.Fatalf("read: %v", err)
	}
	if string(data) != string(jpeg) {
		t.Fatal("jpeg bytes mismatch")
	}
}

func TestPersistFrameImageRejectsNonJPEG(t *testing.T) {
	dir := t.TempDir()
	for name, payload := range map[string][]byte{
		"zero-filled": make([]byte, 19500),
		"truncated":   {0xff, 0xd8, 0xff, 0xe0, 0x00},
		"text":        []byte("not a jpeg"),
	} {
		encoded := base64.StdEncoding.EncodeToString(payload)
		if _, err := PersistFrameImage(dir, "unit-test", time.Unix(0, 0).UTC(), encoded); err == nil {
			t.Fatalf("%s: expected rejection", name)
		}
	}
}

func TestPersistFrameImageUniquePathPerImage(t *testing.T) {
	dir := t.TempDir()
	jpeg := []byte{0xff, 0xd8, 0xff, 0xd9}
	encoded := base64.StdEncoding.EncodeToString(jpeg)
	at := time.Date(2026, 12, 10, 14, 54, 55, 0, time.UTC)
	first, err := PersistFrameImage(dir, "unit-test", at, encoded)
	if err != nil {
		t.Fatalf("persist first: %v", err)
	}
	second, err := PersistFrameImage(dir, "unit-test", at, encoded)
	if err != nil {
		t.Fatalf("persist second: %v", err)
	}
	if first == second {
		t.Fatalf("same-second images share a path: %s", first)
	}
	if !IsValidJPEGFile(first) || IsValidJPEGFile(filepath.Join(dir, "missing.jpg")) {
		t.Fatal("IsValidJPEGFile mismatch")
	}
}