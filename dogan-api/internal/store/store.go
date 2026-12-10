package store

import (
	"errors"
	"time"

	"github.com/dogan/dogan-server/internal/models"
)

var (
	ErrFrameNotFound   = errors.New("frame not found for device")
	ErrMetricsNotFound = errors.New("device metrics not found")
	ErrActionNotFound  = errors.New("action not found")
	ErrDeviceNotFound  = errors.New("device not found")
)

type FrameStore interface {
	SaveFrame(frame models.FrameRecord) error
	GetLastFrame(deviceID string) (models.FrameRecord, error)
	ListFrames(limit int) ([]models.FrameRecord, error)
	ListFramesSince(from time.Time, limit int) ([]models.FrameRecord, error)
	GetFrameByID(imageID int64) (models.FrameRecord, error)
	// DeleteFrame removes one stored image row and returns its file path so
	// the caller can unlink the JPEG (and its thumbnail).
	DeleteFrame(imageID int64) (string, error)
	// DeleteAllFrames removes every stored image row and returns all file
	// paths (the "flush gallery" operation).
	DeleteAllFrames() ([]string, error)
}

type MetricsStore interface {
	SaveMetrics(metrics models.DeviceMetricsRecord) error
	GetLatestMetrics(deviceID string) (models.DeviceMetricsRecord, error)
	ListMetricsHistory(deviceID string, from, to time.Time, limit int) ([]models.DeviceMetricsRecord, error)
	ListMetricsBuckets(deviceID string, from, to time.Time, bucketSeconds int) ([]models.DeviceMetricsRecord, error)
}

type LoginLogStore interface {
	SaveLoginLog(ip, username, browserInfo string, success bool) error
	ListLoginLogs(limit int) ([]models.LoginLogRecord, error)
}

type ActionStore interface {
	CreateAction(action models.PhoneActionRecord) (models.PhoneActionRecord, error)
	GetPendingActions(deviceID string) ([]models.PhoneActionRecord, error)
	AcknowledgeAction(actionID int64, status string) error
}

type SettingsStore interface {
	UpsertSetting(setting models.AppSettingRecord) error
	GetSettings(platform string) ([]models.AppSettingRecord, error)
}

type DeviceStore interface {
	ListDevices() ([]models.DeviceListItem, error)
	GetDeviceName(deviceID string) (string, error)
	DeleteDevice(deviceID string) error
	EnsureDevice(deviceID string, deviceName string) error
}

type DiagnosticAudioStore interface {
	SaveDiagnosticAudio(deviceID, segmentID, path string, startMs, endMs int64, rmsPeak float64, linkedAlertID, mode string) error
}

type VisionStore interface {
	SaveVisionAnalysis(record models.VisionAnalysisRecord) (models.VisionAnalysisRecord, error)
	GetLatestVisionAnalysis(deviceID string) (models.VisionAnalysisRecord, error)
}

var ErrVisionAnalysisNotFound = errors.New("vision analysis not found for device")

type RetentionStore interface {
	PurgeExpiredFrames(cutoff time.Time) ([]string, error)
	PurgeExpiredMetrics(cutoff time.Time) error
}

func NormalizeCapturedAt(capturedAt time.Time) time.Time {
	if capturedAt.IsZero() {
		return time.Now().UTC()
	}
	return capturedAt.UTC()
}

func NormalizeRecordedAt(recordedAt time.Time) time.Time {
	if recordedAt.IsZero() {
		return time.Now().UTC()
	}
	return recordedAt.UTC()
}
