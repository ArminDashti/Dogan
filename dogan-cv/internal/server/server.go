package server

import (
	"encoding/base64"
	"encoding/json"
	"fmt"
	"net/http"
	"strings"

	"github.com/dogan/dogan-cv/internal/pont"
)

// Server is dogan-cv's HTTP surface: a standalone, stateless vision service.
// It stores nothing — a caller POSTs an image and a prompt, and gets the
// model's analysis back. Frame storage belongs to the caller (dogan-api).
type Server struct {
	pont *pont.Client
}

func New(client *pont.Client) *Server {
	return &Server{pont: client}
}

func (server *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /health", server.health)
	mux.HandleFunc("POST /analyze", server.analyze)
	return mux
}

func (server *Server) health(writer http.ResponseWriter, _ *http.Request) {
	writeJSON(writer, http.StatusOK, map[string]any{
		"status":  "ok",
		"vision":  server.pont.Enabled(),
		"service": "dogan-cv",
	})
}

type analyzeRequest struct {
	// Image is the base64-encoded image bytes (a data: URL is also accepted).
	Image     string `json:"image"`
	Prompt    string `json:"prompt"`
	SessionID string `json:"session_id"`
	MimeType  string `json:"mime_type"`
}

// Detection is one object the vision model found in an image; Box coordinates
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

type analyzeResponse struct {
	Analysis   string      `json:"analysis"`
	Detections []Detection `json:"detections"`
	Model      string      `json:"model"`
	Prompt     string      `json:"prompt"`
}

func (server *Server) analyze(writer http.ResponseWriter, request *http.Request) {
	if !server.pont.Enabled() {
		writeError(writer, http.StatusServiceUnavailable, "opencode go is not configured")
		return
	}
	var payload analyzeRequest
	if err := json.NewDecoder(request.Body).Decode(&payload); err != nil {
		writeError(writer, http.StatusBadRequest, "invalid request body")
		return
	}

	imageBytes, err := decodeImage(payload.Image)
	if err != nil {
		writeError(writer, http.StatusBadRequest, err.Error())
		return
	}

	prompt := payload.Prompt
	if strings.TrimSpace(prompt) == "" {
		prompt = server.pont.DefaultPrompt()
	}
	analysis, err := server.pont.AnalyzeImage(request.Context(), imageBytes, payload.MimeType, prompt, payload.SessionID)
	if err != nil {
		writeError(writer, http.StatusBadGateway, err.Error())
		return
	}
	analysisText, detections := parseAnalysis(analysis)
	writeJSON(writer, http.StatusOK, analyzeResponse{
		Analysis:   analysisText,
		Detections: detections,
		Model:      server.pont.Model(),
		Prompt:     prompt,
	})
}

// parseAnalysis extracts the JSON {analysis, detections} object the detection
// prompt asks for; plain-text replies fall back to analysis with no detections.
func parseAnalysis(raw string) (string, []Detection) {
	raw = strings.TrimSpace(raw)
	if start, end := strings.Index(raw, "{"), strings.LastIndex(raw, "}"); start >= 0 && end > start {
		var parsed struct {
			Analysis   string      `json:"analysis"`
			Detections []Detection `json:"detections"`
		}
		if err := json.Unmarshal([]byte(raw[start:end+1]), &parsed); err == nil {
			text := strings.TrimSpace(parsed.Analysis)
			if text == "" {
				text = raw
			}
			return text, sanitizeDetections(parsed.Detections)
		}
	}
	return raw, []Detection{}
}

func sanitizeDetections(detections []Detection) []Detection {
	clean := make([]Detection, 0, len(detections))
	for _, detection := range detections {
		detection.Label = strings.TrimSpace(detection.Label)
		detection.Box.XMin = clampCoord(detection.Box.XMin)
		detection.Box.YMin = clampCoord(detection.Box.YMin)
		detection.Box.XMax = clampCoord(detection.Box.XMax)
		detection.Box.YMax = clampCoord(detection.Box.YMax)
		if detection.Label == "" || detection.Box.XMax <= detection.Box.XMin || detection.Box.YMax <= detection.Box.YMin {
			continue
		}
		if detection.Confidence < 0 {
			detection.Confidence = 0
		}
		if detection.Confidence > 1 {
			detection.Confidence = 1
		}
		clean = append(clean, detection)
	}
	return clean
}

func clampCoord(value int) int {
	if value < 0 {
		return 0
	}
	if value > 1000 {
		return 1000
	}
	return value
}

func decodeImage(image string) ([]byte, error) {
	payload := strings.TrimSpace(image)
	if payload == "" {
		return nil, fmt.Errorf("image is required")
	}
	if commaIndex := strings.Index(payload, ","); strings.HasPrefix(payload, "data:") && commaIndex != -1 {
		payload = payload[commaIndex+1:]
	}
	decoded, err := base64.StdEncoding.DecodeString(payload)
	if err != nil {
		return nil, fmt.Errorf("decode image: %w", err)
	}
	if len(decoded) == 0 {
		return nil, fmt.Errorf("image is empty")
	}
	return decoded, nil
}

func writeError(writer http.ResponseWriter, status int, message string) {
	writeJSON(writer, status, map[string]string{"error": message})
}

func writeJSON(writer http.ResponseWriter, status int, payload any) {
	writer.Header().Set("Content-Type", "application/json")
	writer.WriteHeader(status)
	_ = json.NewEncoder(writer).Encode(payload)
}
