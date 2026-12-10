package frames

import (
	"encoding/base64"
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"time"
)

func Persist(framesDir, deviceID string, capturedAt time.Time, imageData string) (string, error) {
	decodedImage, err := Decode(imageData)
	if err != nil {
		return "", err
	}
	return Write(framesDir, deviceID, capturedAt, decodedImage)
}

// IsJPEGData reports whether data looks like a complete JPEG (SOI ... EOI).
// Zero-filled/truncated payloads must never reach disk: the API serves
// stored files as image/jpeg, so garbage rendered as broken gallery images.
func IsJPEGData(data []byte) bool {
	if len(data) < 4 || data[0] != 0xff || data[1] != 0xd8 {
		return false
	}
	end := len(data)
	for end > 2 && data[end-1] == 0x00 {
		end--
	}
	return data[end-2] == 0xff && data[end-1] == 0xd9
}

func Write(framesDir, deviceID string, capturedAt time.Time, imageBytes []byte) (string, error) {
	if len(imageBytes) == 0 {
		return "", fmt.Errorf("image is empty")
	}
	if !IsJPEGData(imageBytes) {
		return "", fmt.Errorf("image is not a valid JPEG")
	}
	if err := os.MkdirAll(framesDir, 0o755); err != nil {
		return "", fmt.Errorf("create frames directory: %w", err)
	}
	// Rear+front (and same-second retries) share one capturedAt; a
	// second-precision name made them overwrite each other's file.
	fileName := fmt.Sprintf("%s-%s-%d.jpg", sanitize(deviceID), capturedAt.UTC().Format("060102-150405"), time.Now().UTC().UnixNano())
	framePath := filepath.Join(framesDir, fileName)
	if err := os.WriteFile(framePath, imageBytes, 0o644); err != nil {
		return "", fmt.Errorf("write frame image: %w", err)
	}
	return framePath, nil
}

func Decode(imageData string) ([]byte, error) {
	payload := strings.TrimSpace(imageData)
	if payload == "" {
		return nil, fmt.Errorf("image_data is empty")
	}
	if commaIndex := strings.Index(payload, ","); strings.HasPrefix(payload, "data:") && commaIndex != -1 {
		payload = payload[commaIndex+1:]
	}
	decodedImage, err := base64.StdEncoding.DecodeString(payload)
	if err != nil {
		return nil, fmt.Errorf("decode image_data: %w", err)
	}
	if len(decodedImage) == 0 {
		return nil, fmt.Errorf("image is empty")
	}
	return decodedImage, nil
}

func sanitize(value string) string {
	replaced := strings.Map(func(character rune) rune {
		switch character {
		case '\\', '/', ':', '*', '?', '"', '<', '>', '|', ' ':
			return '-'
		default:
			return character
		}
	}, value)
	replaced = strings.Trim(replaced, "-")
	if replaced == "" {
		return "device"
	}
	return replaced
}
