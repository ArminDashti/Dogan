package models

import "time"

type AuthRequest struct {
	Username   string `json:"username"`
	Password   string `json:"password"`
	APIKey     string `json:"api_key"`
	DeviceID   string `json:"device_id"`
	DeviceName string `json:"device_name,omitempty"`
}

type DeviceRegisterRequest struct {
	DeviceID   string `json:"device_id" binding:"required"`
	DeviceName string `json:"device_name,omitempty"`
}

type AuthResponse struct {
	Token     string    `json:"token"`
	ExpiresAt time.Time `json:"expires_at"`
}

type HealthResponse struct {
	Status    string    `json:"status"`
	Timestamp time.Time `json:"timestamp"`
}

type EndpointDescriptor struct {
	Method      string `json:"method"`
	Path        string `json:"path"`
	Description string `json:"description"`
	Auth        bool   `json:"auth_required"`
}

type FramePayload struct {
	DeviceID   string    `json:"device_id" binding:"required"`
	ImageData  string    `json:"image_data" binding:"required"`
	CapturedAt time.Time `json:"captured_at"`
}

type Device struct {
	ID         int64  `json:"id"`
	DeviceName string `json:"device_name"`
	MACAddress string `json:"mac_address"`
}

type FrameRecord struct {
	ID         int64     `json:"id,omitempty"`
	DeviceID   string    `json:"device_id"`
	Path       string    `json:"path,omitempty"`
	ImageData  string    `json:"image_data,omitempty"`
	CapturedAt time.Time `json:"captured_at"`
	ReceivedAt time.Time `json:"received_at"`
}

type DeviceMetricsPayload struct {
	DeviceID       string    `json:"device_id" binding:"required"`
	DeviceName     string    `json:"device_name,omitempty"`
	BatteryLevel   *float64  `json:"battery_level_percent,omitempty"`
	SignalStrength *int      `json:"signal_strength_dbm,omitempty"`
	Sim1SignalDbm  *int      `json:"sim1_signal_dbm,omitempty"`
	Sim2SignalDbm  *int      `json:"sim2_signal_dbm,omitempty"`
	NetworkType    string    `json:"network_type,omitempty"`
	TemperatureC   *float64  `json:"temperature_celsius,omitempty"`
	Latitude       *float64  `json:"latitude,omitempty"`
	Longitude      *float64  `json:"longitude,omitempty"`
	RecordedAt     time.Time `json:"recorded_at"`
}

type DeviceMetricsRecord struct {
	DeviceID string `json:"device_id"`
	// DeviceName is the phone's human-readable name; SaveMetrics stores it on
	// the devices row (never written to android_telemetry).
	DeviceName       string    `json:"device_name,omitempty"`
	BatteryLevel     *float64  `json:"battery_level_percent,omitempty"`
	SignalStrength   *int      `json:"signal_strength_dbm,omitempty"`
	Sim1SignalDbm    *int      `json:"sim1_signal_dbm,omitempty"`
	Sim2SignalDbm    *int      `json:"sim2_signal_dbm,omitempty"`
	NetworkType      string    `json:"network_type,omitempty"`
	TemperatureC     *float64  `json:"temperature_celsius,omitempty"`
	Latitude         *float64  `json:"latitude,omitempty"`
	Longitude        *float64  `json:"longitude,omitempty"`
	CabinNoiseRMS    *float64  `json:"cabin_noise_rms,omitempty"`
	GPSSignalQuality string    `json:"gps_signal_quality,omitempty"`
	SpeedKmh         *float64  `json:"speed_kmh,omitempty"`
	AmbientLightLux  *float64  `json:"ambient_light_lux,omitempty"`
	ServerLatencyMs  *int      `json:"server_latency_ms,omitempty"`
	DeviceIPAddress  string    `json:"device_ip_address,omitempty"`
	Jolt             *float64  `json:"jolt,omitempty"`
	CPUUsagePercent  *float64  `json:"cpu_usage_percent,omitempty"`
	RAMUsagePercent  *float64  `json:"ram_usage_percent,omitempty"`
	RecordedAt       time.Time `json:"recorded_at"`
	ReceivedAt       time.Time `json:"received_at"`
}

type GPSLocation struct {
	Latitude  float64 `json:"latitude"`
	Longitude float64 `json:"longitude"`
}

// TelemetryPayload is the Android unified telemetry body (POST /telemetry).
type TelemetryPayload struct {
	DeviceID                 string       `json:"device_id" binding:"required"`
	DeviceName               string       `json:"device_name,omitempty"`
	RecordedAt               time.Time    `json:"recorded_at"`
	GPSLocation              *GPSLocation `json:"gps_location"`
	GPSSignalQuality         string       `json:"gps_signal_quality"`
	SpeedKmh                 float64      `json:"speed_kmh"`
	NetworkSignalStrengthDbm int          `json:"network_signal_strength_dbm"`
	Sim1SignalDbm            *int         `json:"sim1_signal_dbm,omitempty"`
	Sim2SignalDbm            *int         `json:"sim2_signal_dbm,omitempty"`
	NetworkType              string       `json:"network_type"`
	CabinNoiseRMS            float64      `json:"cabin_noise_rms"`
	BatteryTemperatureC      float64      `json:"battery_temperature_celsius"`
	BatteryPercentage        int          `json:"battery_percentage"`
	RearCameraFrameBase64    string       `json:"rear_camera_frame_base64"`
	FrontCameraFrameBase64   string       `json:"front_camera_frame_base64"`
	AmbientLightLux          float64      `json:"ambient_light_lux"`
	ServerLatencyMs          int          `json:"server_latency_ms"`
	DeviceIPAddress          string       `json:"device_ip_address"`
	CPUUsagePercent          *float64     `json:"cpu_usage_percent,omitempty"`
	RAMUsagePercent          *float64     `json:"ram_usage_percent,omitempty"`
	Jolt                     float64      `json:"jolt"`
}

// DeviceTelemetrySnapshot is the web live dashboard shape (GET /devices/:id/telemetry).
type DeviceTelemetrySnapshot struct {
	DeviceID                  string    `json:"device_id"`
	BatteryPercent            float64   `json:"battery_percent"`
	BatteryTemperatureCelsius float64   `json:"battery_temperature_celsius"`
	NoiseDb                   float64   `json:"noise_db"`
	Jolt                      float64   `json:"jolt"`
	SignalStrength            float64   `json:"signal_strength"`
	Sim1SignalDbm             float64   `json:"sim1_signal_dbm"`
	Sim2SignalDbm             float64   `json:"sim2_signal_dbm"`
	NetworkType               string    `json:"network_type"`
	ServerPhoneLatencyMs      float64   `json:"server_phone_latency_ms"`
	ServerWebLatencyMs        float64   `json:"server_web_latency_ms"`
	RecordedAt                time.Time `json:"recorded_at"`
}

type MetricReading struct {
	Timestamp                 time.Time `json:"timestamp"`
	BatteryPercent            float64   `json:"battery_percent"`
	BatteryTemperatureCelsius float64   `json:"battery_temperature_celsius"`
	NoiseDb                   float64   `json:"noise_db"`
	Jolt                      float64   `json:"jolt"`
	SignalStrength            float64   `json:"signal_strength"`
	Sim1SignalDbm             float64   `json:"sim1_signal_dbm"`
	Sim2SignalDbm             float64   `json:"sim2_signal_dbm"`
	NetworkType               string    `json:"network_type"`
	ServerPhoneLatencyMs      float64   `json:"server_phone_latency_ms"`
}

type DeviceMetricsHistory struct {
	DeviceID   string `json:"device_id"`
	DeviceName string `json:"device_name"`
	Current    struct {
		BatteryPercent            float64   `json:"battery_percent"`
		BatteryTemperatureCelsius float64   `json:"battery_temperature_celsius"`
		NoiseDb                   float64   `json:"noise_db"`
		Jolt                      float64   `json:"jolt"`
		SignalStrength            float64   `json:"signal_strength"`
		Sim1SignalDbm             float64   `json:"sim1_signal_dbm"`
		Sim2SignalDbm             float64   `json:"sim2_signal_dbm"`
		NetworkType               string    `json:"network_type"`
		ServerPhoneLatencyMs      float64   `json:"server_phone_latency_ms"`
		RecordedAt                time.Time `json:"recorded_at"`
	} `json:"current"`
	History []MetricReading `json:"history"`
}

type CaptureResponse struct {
	ImageID    string    `json:"image_id"`
	URL        string    `json:"url,omitempty"`
	CapturedAt time.Time `json:"captured_at"`
}

type GalleryImage struct {
	ID           string    `json:"id"`
	URL          string    `json:"url"`
	ThumbnailURL string    `json:"thumbnail_url,omitempty"`
	Caption      string    `json:"caption,omitempty"`
	CapturedAt   time.Time `json:"captured_at"`
	DeviceID     string    `json:"device_id,omitempty"`
}

// GalleryImagesPage is the paginated ListImages response (only returned when
// the caller passes page/pageSize; without them the handler still returns a
// plain []GalleryImage for older clients).
type GalleryImagesPage struct {
	Images     []GalleryImage `json:"images"`
	Total      int            `json:"total"`
	Page       int            `json:"page"`
	PageSize   int            `json:"page_size"`
	TotalPages int            `json:"total_pages"`
}

type SoundManifestEntry struct {
	ID        string `json:"id"`
	URL       string `json:"url"`
	SHA256    string `json:"sha256"`
	AlertType string `json:"alert_type"`
	Format    string `json:"format"`
}

type DiagnosticAudioMetadata struct {
	SegmentID     string  `json:"segment_id"`
	StartMs       int64   `json:"start_ms"`
	EndMs         int64   `json:"end_ms"`
	RMSPeak       float64 `json:"rms_peak"`
	LinkedAlertID string  `json:"linked_alert_id"`
	Mode          string  `json:"mode"`
	DeviceID      string  `json:"device_id"`
}

type WebSettingsPayload struct {
	NotificationsEnabled  *bool    `json:"notifications_enabled"`
	TemperatureUnit       *string  `json:"temperature_unit"`
	NoiseAlertThresholdDb *float64 `json:"noise_alert_threshold_db"`
	DefaultDeviceID       *string  `json:"default_device_id"`
}

type WebSettingsResponse struct {
	NotificationsEnabled  bool    `json:"notifications_enabled"`
	TemperatureUnit       string  `json:"temperature_unit"`
	NoiseAlertThresholdDb float64 `json:"noise_alert_threshold_db"`
	DefaultDeviceID       string  `json:"default_device_id,omitempty"`
}

type PhoneActionPayload struct {
	DeviceID   string         `json:"device_id" binding:"required"`
	ActionType string         `json:"action_type" binding:"required"`
	Payload    map[string]any `json:"payload"`
}

type PhoneActionRecord struct {
	ID         int64          `json:"id"`
	DeviceID   string         `json:"device_id"`
	ActionType string         `json:"action_type"`
	Payload    map[string]any `json:"payload"`
	SentAt     time.Time      `json:"sent_at"`
	Status     string         `json:"status"`
}

type PhoneActionAckPayload struct {
	Status string `json:"status"`
}

type AppSettingPayload struct {
	Platform string `json:"platform" binding:"required"`
	Key      string `json:"key" binding:"required"`
	Value    string `json:"value" binding:"required"`
}

type AppSettingRecord struct {
	Platform  string    `json:"platform"`
	Key       string    `json:"key"`
	Value     string    `json:"value"`
	UpdatedAt time.Time `json:"updated_at"`
}

type LoginLogRecord struct {
	ID          int64     `json:"id"`
	IP          string    `json:"ip"`
	Username    string    `json:"username"`
	BrowserInfo string    `json:"browser_info"`
	AttemptedAt time.Time `json:"attempted_at"`
	Success     bool      `json:"success"`
}

type DeviceListItem struct {
	ID                 string     `json:"id"`
	Name               string     `json:"name"`
	Status             string     `json:"status"`
	OS                 string     `json:"os"`
	Mode               string     `json:"mode,omitempty"`
	BatteryPercent     *float64   `json:"battery_percent,omitempty"`
	TemperatureCelsius *float64   `json:"temperature_celsius,omitempty"`
	Location           string     `json:"location,omitempty"`
	LatencyMs          *int       `json:"latency_ms,omitempty"`
	LastUpdate         *time.Time `json:"last_update,omitempty"`
}

type WebLoginRequest struct {
	Email    string `json:"email" binding:"required"`
	Password string `json:"password" binding:"required"`
}

type WebUser struct {
	ID    string `json:"id"`
	Email string `json:"email"`
	Name  string `json:"name"`
}

type WebAuthResponse struct {
	Token string  `json:"token"`
	User  WebUser `json:"user"`
}

type ErrorResponse struct {
	Error string `json:"error"`
}

type VisionAnalyzeRequest struct {
	DeviceID    string `json:"device_id"`
	ImageID     int64  `json:"image_id"`
	ImageBase64 string `json:"image_base64"`
	Prompt      string `json:"prompt"`
}

// Detection is one object the vision model found in a frame; Box coordinates
// are normalized to 0-1000 of image width/height.
type Detection struct {
	Label      string      `json:"label"`
	Confidence float64     `json:"confidence"`
	Box        BoundingBox `json:"box"`
}

type BoundingBox struct {
	XMin int `json:"x_min"`
	YMin int `json:"y_min"`
	XMax int `json:"x_max"`
	YMax int `json:"y_max"`
}

type VisionAnalyzeResponse struct {
	DeviceID   string      `json:"device_id,omitempty"`
	ImageID    int64       `json:"image_id,omitempty"`
	Model      string      `json:"model"`
	Analysis   string      `json:"analysis"`
	Detections []Detection `json:"detections"`
	AnalyzedAt time.Time   `json:"analyzed_at"`
}

type VisionAnalysisRecord struct {
	ID         int64       `json:"id"`
	DeviceID   string      `json:"device_id"`
	ImageID    *int64      `json:"image_id,omitempty"`
	Model      string      `json:"model"`
	Prompt     string      `json:"prompt"`
	Analysis   string      `json:"analysis"`
	Detections []Detection `json:"detections"`
	AnalyzedAt time.Time   `json:"analyzed_at"`
}
