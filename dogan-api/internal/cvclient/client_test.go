package cvclient

import (
	"context"
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestAnalyze(t *testing.T) {
	var gotPath, gotImageField string
	server := httptest.NewServer(http.HandlerFunc(func(writer http.ResponseWriter, request *http.Request) {
		gotPath = request.URL.Path
		body, _ := io.ReadAll(request.Body)
		var payload map[string]string
		_ = json.Unmarshal(body, &payload)
		gotImageField = payload["image"]
		writer.Header().Set("Content-Type", "application/json")
		_, _ = writer.Write([]byte(`{"analysis":"a car","model":"glm","prompt":"look","detections":[{"label":"car","confidence":0.9,"box":{"x_min":10,"y_min":20,"x_max":300,"y_max":400}}]}`))
	}))
	defer server.Close()

	client := New(server.URL)
	analysis, err := client.Analyze(context.Background(), []byte{1, 2}, "look", "dogan-d1")
	if err != nil || analysis.Analysis != "a car" || analysis.Model != "glm" {
		t.Fatalf("analysis=%+v err=%v", analysis, err)
	}
	if len(analysis.Detections) != 1 || analysis.Detections[0].Label != "car" || analysis.Detections[0].Box.XMax != 300 {
		t.Fatalf("detections=%+v", analysis.Detections)
	}
	if gotPath != "/analyze" || gotImageField == "" {
		t.Fatalf("path=%q image=%q", gotPath, gotImageField)
	}
}

func TestDisabledClient(t *testing.T) {
	client := New("")
	if client.Enabled() {
		t.Fatal("expected disabled")
	}
	if _, err := client.Analyze(context.Background(), []byte{1}, "", ""); err == nil {
		t.Fatal("expected error")
	}
}
