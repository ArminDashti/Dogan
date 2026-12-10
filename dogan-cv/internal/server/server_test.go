package server

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/dogan/dogan-cv/internal/pont"
)

func TestSaveFrameRejectsBadBase64(t *testing.T) {
	handler := New(t.TempDir(), pont.NewClient("", "", "", "")).Handler()
	request := httptest.NewRequest(http.MethodPost, "/frames", strings.NewReader(`{"device_id":"d1","image_data":"@@@"}`))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusBadRequest {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
}

func TestSaveFrameRejectsNonJPEG(t *testing.T) {
	handler := New(t.TempDir(), pont.NewClient("", "", "", "")).Handler()
	// Base64 of zero-filled bytes: valid base64, not a JPEG.
	zeros := `{"device_id":"d1","image_data":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="}`
	request := httptest.NewRequest(http.MethodPost, "/frames", strings.NewReader(zeros))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusBadRequest {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
}

func TestAnalyzeRequiresAPIKey(t *testing.T) {
	handler := New(t.TempDir(), pont.NewClient("", "", "", "")).Handler()
	request := httptest.NewRequest(http.MethodPost, "/analyze", strings.NewReader(`{"image_data":"aGk="}`))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusServiceUnavailable {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
}

func fakeVisionUpstream(t *testing.T, content string) *httptest.Server {
	t.Helper()
	return httptest.NewServer(http.HandlerFunc(func(writer http.ResponseWriter, request *http.Request) {
		body, _ := json.Marshal(map[string]any{
			"choices": []map[string]any{{"message": map[string]any{"content": content}}},
		})
		writer.Header().Set("Content-Type", "application/json")
		_, _ = writer.Write(body)
	}))
}

func analyzeViaFakeUpstream(t *testing.T, content string) (analyzeResponse, string) {
	t.Helper()
	upstream := fakeVisionUpstream(t, content)
	defer upstream.Close()
	handler := New(t.TempDir(), pont.NewClient(upstream.URL, "oc_sk_test", "glm-5.3-flash", "")).Handler()
	request := httptest.NewRequest(http.MethodPost, "/analyze", strings.NewReader(`{"image_data":"aGk="}`))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusOK {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
	var parsed analyzeResponse
	if err := json.Unmarshal(response.Body.Bytes(), &parsed); err != nil {
		t.Fatalf("decode response: %v", err)
	}
	return parsed, response.Body.String()
}

func TestAnalyzeReturnsDetections(t *testing.T) {
	content := "```json\n" +
		`{"analysis":"Two vehicles on a street.","detections":[` +
		`{"label":"car","confidence":0.9,"box":{"x_min":10,"y_min":20,"x_max":300,"y_max":400}},` +
		`{"label":"","confidence":0.5,"box":{"x_min":0,"y_min":0,"x_max":10,"y_max":10}},` +
		`{"label":"person","confidence":1.4,"box":{"x_min":-5,"y_min":0,"x_max":1200,"y_max":50}}]}` +
		"\n```"
	parsed, _ := analyzeViaFakeUpstream(t, content)
	if parsed.Analysis != "Two vehicles on a street." {
		t.Fatalf("analysis = %q", parsed.Analysis)
	}
	if len(parsed.Detections) != 2 {
		t.Fatalf("detections = %+v", parsed.Detections)
	}
	if parsed.Detections[0].Label != "car" || parsed.Detections[0].Box.XMax != 300 {
		t.Fatalf("first detection = %+v", parsed.Detections[0])
	}
	person := parsed.Detections[1]
	if person.Label != "person" || person.Confidence != 1 || person.Box.XMin != 0 || person.Box.XMax != 1000 {
		t.Fatalf("person detection = %+v", person)
	}
}

func TestAnalyzePlainTextFallback(t *testing.T) {
	parsed, body := analyzeViaFakeUpstream(t, "A quiet street.")
	if parsed.Analysis != "A quiet street." || len(parsed.Detections) != 0 {
		t.Fatalf("parsed = %+v", parsed)
	}
	if !strings.Contains(body, `"detections":[]`) {
		t.Fatalf("body = %s", body)
	}
}
