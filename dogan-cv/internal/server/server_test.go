package server

import (
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/dogan/dogan-cv/internal/pont"
)

func TestAnalyzeRequiresAPIKey(t *testing.T) {
	handler := New(pont.NewClient("", "", "", "")).Handler()
	request := httptest.NewRequest(http.MethodPost, "/analyze", strings.NewReader(`{"image":"aGk=","prompt":"look"}`))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusServiceUnavailable {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
}

func TestAnalyzeRequiresImage(t *testing.T) {
	handler := New(pont.NewClient("http://unused", "oc_sk_test", "glm-5.3-flash", "")).Handler()
	request := httptest.NewRequest(http.MethodPost, "/analyze", strings.NewReader(`{"prompt":"look"}`))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusBadRequest {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
}

func fakeVisionUpstream(t *testing.T, content string, gotPrompt *string) *httptest.Server {
	t.Helper()
	return httptest.NewServer(http.HandlerFunc(func(writer http.ResponseWriter, request *http.Request) {
		body, _ := io.ReadAll(request.Body)
		var payload struct {
			Messages []struct {
				Content []struct {
					Type string `json:"type"`
					Text string `json:"text"`
				} `json:"content"`
			} `json:"messages"`
		}
		if err := json.Unmarshal(body, &payload); err == nil && len(payload.Messages) > 0 {
			for _, part := range payload.Messages[0].Content {
				if part.Type == "text" {
					*gotPrompt = part.Text
				}
			}
		}
		response, _ := json.Marshal(map[string]any{
			"choices": []map[string]any{{"message": map[string]any{"content": content}}},
		})
		writer.Header().Set("Content-Type", "application/json")
		_, _ = writer.Write(response)
	}))
}

func analyzeViaFakeUpstream(t *testing.T, content, prompt string) (analyzeResponse, string, string) {
	t.Helper()
	var gotPrompt string
	upstream := fakeVisionUpstream(t, content, &gotPrompt)
	defer upstream.Close()
	handler := New(pont.NewClient(upstream.URL, "oc_sk_test", "glm-5.3-flash", "")).Handler()
	requestBody, _ := json.Marshal(map[string]string{"image": "aGk=", "prompt": prompt})
	request := httptest.NewRequest(http.MethodPost, "/analyze", strings.NewReader(string(requestBody)))
	response := httptest.NewRecorder()
	handler.ServeHTTP(response, request)
	if response.Code != http.StatusOK {
		t.Fatalf("status = %d body = %s", response.Code, response.Body.String())
	}
	var parsed analyzeResponse
	if err := json.Unmarshal(response.Body.Bytes(), &parsed); err != nil {
		t.Fatalf("decode response: %v", err)
	}
	return parsed, response.Body.String(), gotPrompt
}

func TestAnalyzeTakesImageAndPrompt(t *testing.T) {
	parsed, _, gotPrompt := analyzeViaFakeUpstream(t, "A quiet street.", "Count the cars.")
	if gotPrompt != "Count the cars." {
		t.Fatalf("upstream prompt = %q", gotPrompt)
	}
	if parsed.Prompt != "Count the cars." {
		t.Fatalf("response prompt = %q", parsed.Prompt)
	}
}

func TestAnalyzeReturnsDetections(t *testing.T) {
	content := "```json\n" +
		`{"analysis":"Two vehicles on a street.","detections":[` +
		`{"label":"car","confidence":0.9,"box":{"x_min":10,"y_min":20,"x_max":300,"y_max":400}},` +
		`{"label":"","confidence":0.5,"box":{"x_min":0,"y_min":0,"x_max":10,"y_max":10}},` +
		`{"label":"person","confidence":1.4,"box":{"x_min":-5,"y_min":0,"x_max":1200,"y_max":50}}]}` +
		"\n```"
	parsed, _, _ := analyzeViaFakeUpstream(t, content, "")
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
	parsed, body, _ := analyzeViaFakeUpstream(t, "A quiet street.", "")
	if parsed.Analysis != "A quiet street." || len(parsed.Detections) != 0 {
		t.Fatalf("parsed = %+v", parsed)
	}
	if !strings.Contains(body, `"detections":[]`) {
		t.Fatalf("body = %s", body)
	}
}
