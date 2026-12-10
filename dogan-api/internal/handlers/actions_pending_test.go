package handlers

import (
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/dogan/dogan-server/internal/models"
	"github.com/gin-gonic/gin"
)

type fakeActionStore struct {
	calls  int
	action *models.PhoneActionRecord
}

func (fake *fakeActionStore) CreateAction(action models.PhoneActionRecord) (models.PhoneActionRecord, error) {
	return action, nil
}

func (fake *fakeActionStore) GetPendingActions(deviceID string) ([]models.PhoneActionRecord, error) {
	fake.calls++
	if fake.action != nil && fake.calls >= 3 {
		return []models.PhoneActionRecord{*fake.action}, nil
	}
	return []models.PhoneActionRecord{}, nil
}

func (fake *fakeActionStore) AcknowledgeAction(actionID int64, status string) error {
	return nil
}

func pendingContext(url string) (*gin.Context, *httptest.ResponseRecorder) {
	gin.SetMode(gin.TestMode)
	recorder := httptest.NewRecorder()
	context, _ := gin.CreateTestContext(recorder)
	context.Request = httptest.NewRequest(http.MethodGet, url, nil)
	return context, recorder
}

func TestPendingActionsLongPollReturnsWhenAskArrives(t *testing.T) {
	store := &fakeActionStore{action: &models.PhoneActionRecord{ID: 7, DeviceID: "d1", ActionType: "capture"}}
	handler := NewActionsHandler(store)
	context, recorder := pendingContext("/actions/pending?device-id=d1&wait_sec=5")

	started := time.Now()
	handler.GetPendingActions(context)

	if elapsed := time.Since(started); elapsed > 3*time.Second {
		t.Fatalf("long-poll did not return promptly when ask arrived: %v", elapsed)
	}
	if recorder.Code != http.StatusOK {
		t.Fatalf("status = %d, body = %s", recorder.Code, recorder.Body.String())
	}
	if !strings.Contains(recorder.Body.String(), `"action_type":"capture"`) {
		t.Fatalf("expected capture ask in body, got %s", recorder.Body.String())
	}
}

func TestPendingActionsLongPollTimesOutEmpty(t *testing.T) {
	handler := NewActionsHandler(&fakeActionStore{})
	context, recorder := pendingContext("/actions/pending?device-id=d1&wait_sec=1")

	started := time.Now()
	handler.GetPendingActions(context)

	if elapsed := time.Since(started); elapsed < time.Second {
		t.Fatalf("long-poll returned before wait elapsed: %v", elapsed)
	}
	if !strings.Contains(recorder.Body.String(), `"actions":[]`) {
		t.Fatalf("expected empty actions array, got %s", recorder.Body.String())
	}
}
