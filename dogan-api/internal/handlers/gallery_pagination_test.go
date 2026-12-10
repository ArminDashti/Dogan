package handlers

import (
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"testing"
	"time"

	"github.com/dogan/dogan-server/internal/models"
	"github.com/dogan/dogan-server/internal/store"
	"github.com/gin-gonic/gin"
)

type fakeFrameStore struct {
	frames []models.FrameRecord
}

func (fake *fakeFrameStore) SaveFrame(frame models.FrameRecord) error { return nil }

func (fake *fakeFrameStore) GetLastFrame(deviceID string) (models.FrameRecord, error) {
	return models.FrameRecord{}, nil
}

func (fake *fakeFrameStore) ListFrames(limit int) ([]models.FrameRecord, error) {
	return fake.frames, nil
}

func (fake *fakeFrameStore) ListFramesSince(from time.Time, limit int) ([]models.FrameRecord, error) {
	end := limit
	if end > len(fake.frames) {
		end = len(fake.frames)
	}
	return fake.frames[:end], nil
}

func (fake *fakeFrameStore) GetFrameByID(imageID int64) (models.FrameRecord, error) {
	for _, frame := range fake.frames {
		if frame.ID == imageID {
			return frame, nil
		}
	}
	return models.FrameRecord{}, store.ErrFrameNotFound
}

func (fake *fakeFrameStore) DeleteFrame(imageID int64) (string, error) {
	for index, frame := range fake.frames {
		if frame.ID == imageID {
			fake.frames = append(fake.frames[:index], fake.frames[index+1:]...)
			return frame.Path, nil
		}
	}
	return "", store.ErrFrameNotFound
}

func (fake *fakeFrameStore) DeleteAllFrames() ([]string, error) {
	paths := make([]string, 0, len(fake.frames))
	for _, frame := range fake.frames {
		paths = append(paths, frame.Path)
	}
	fake.frames = nil
	return paths, nil
}

func galleryHandlerWithFrames(t *testing.T, count int) *DevicesWebHandler {
	t.Helper()

	dir := t.TempDir()
	// Minimal bytes satisfying store.IsJPEGData (SOI ... EOI).
	jpeg := []byte{0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0xff, 0xd9}

	frames := make([]models.FrameRecord, 0, count)
	for i := 1; i <= count; i++ {
		// Unique path per frame, like PersistFrameImage: delete handlers
		// unlink files, so sharing one path would break sibling frames.
		path := filepath.Join(dir, fmt.Sprintf("frame-%d.jpg", i))
		if err := os.WriteFile(path, jpeg, 0o644); err != nil {
			t.Fatalf("write frame: %v", err)
		}
		frames = append(frames, models.FrameRecord{
			ID:         int64(i),
			DeviceID:   "device-1",
			Path:       path,
			CapturedAt: time.Now().UTC(),
		})
	}

	return NewDevicesWebHandler(nil, &fakeFrameStore{frames: frames}, nil, nil)
}

func listImagesRequest(handler *DevicesWebHandler, url string) *httptest.ResponseRecorder {
	gin.SetMode(gin.TestMode)
	recorder := httptest.NewRecorder()
	context, _ := gin.CreateTestContext(recorder)
	context.Request = httptest.NewRequest(http.MethodGet, url, nil)
	handler.ListImages(context)
	return recorder
}

func TestListImagesPaginatedReturnsOnePage(t *testing.T) {
	handler := galleryHandlerWithFrames(t, 30)

	recorder := listImagesRequest(handler, "http://localhost/images?page=2&pageSize=24")
	if recorder.Code != http.StatusOK {
		t.Fatalf("status = %d, body = %s", recorder.Code, recorder.Body.String())
	}

	var page models.GalleryImagesPage
	if err := json.Unmarshal(recorder.Body.Bytes(), &page); err != nil {
		t.Fatalf("decode page: %v", err)
	}
	if page.Total != 30 || page.Page != 2 || page.PageSize != 24 || page.TotalPages != 2 {
		t.Fatalf("unexpected pagination: %+v", page)
	}
	if len(page.Images) != 6 {
		t.Fatalf("page 2 images = %d, want 6", len(page.Images))
	}
	if page.Images[0].ID != "25" {
		t.Fatalf("first image on page 2 = %q, want 25", page.Images[0].ID)
	}
}

func TestListImagesWithoutParamsReturnsLegacyArray(t *testing.T) {
	handler := galleryHandlerWithFrames(t, 30)

	recorder := listImagesRequest(handler, "http://localhost/images")
	if recorder.Code != http.StatusOK {
		t.Fatalf("status = %d, body = %s", recorder.Code, recorder.Body.String())
	}

	var images []models.GalleryImage
	if err := json.Unmarshal(recorder.Body.Bytes(), &images); err != nil {
		t.Fatalf("decode legacy array: %v", err)
	}
	if len(images) != 30 {
		t.Fatalf("legacy images = %d, want 30", len(images))
	}
}

func TestListImagesInvalidPaginationIsBadRequest(t *testing.T) {
	handler := galleryHandlerWithFrames(t, 3)

	recorder := listImagesRequest(handler, "http://localhost/images?page=abc")
	if recorder.Code != http.StatusBadRequest {
		t.Fatalf("status = %d, body = %s", recorder.Code, recorder.Body.String())
	}
}

func TestListImagesPageBeyondLastIsEmpty(t *testing.T) {
	handler := galleryHandlerWithFrames(t, 30)

	recorder := listImagesRequest(handler, "http://localhost/images?page=9&pageSize=24")
	if recorder.Code != http.StatusOK {
		t.Fatalf("status = %d, body = %s", recorder.Code, recorder.Body.String())
	}

	var page models.GalleryImagesPage
	if err := json.Unmarshal(recorder.Body.Bytes(), &page); err != nil {
		t.Fatalf("decode page: %v", err)
	}
	if len(page.Images) != 0 || page.Total != 30 || page.TotalPages != 2 {
		t.Fatalf("unexpected beyond-last page: %+v", page)
	}
}

// Delete requests go through a real gin engine: a bare handler call never
// flushes a body-less status like 204, which the engine normally writes.
func deleteImageRequest(handler *DevicesWebHandler, id string) *httptest.ResponseRecorder {
	gin.SetMode(gin.TestMode)
	engine := gin.New()
	engine.DELETE("/images/:id", handler.DeleteImage)
	recorder := httptest.NewRecorder()
	engine.ServeHTTP(recorder, httptest.NewRequest(http.MethodDelete, "/images/"+id, nil))
	return recorder
}

func flushImagesRequest(handler *DevicesWebHandler) *httptest.ResponseRecorder {
	gin.SetMode(gin.TestMode)
	engine := gin.New()
	engine.DELETE("/images", handler.DeleteAllImages)
	recorder := httptest.NewRecorder()
	engine.ServeHTTP(recorder, httptest.NewRequest(http.MethodDelete, "/images", nil))
	return recorder
}

func TestDeleteImageRemovesOneFrame(t *testing.T) {
	handler := galleryHandlerWithFrames(t, 3)

	if recorder := deleteImageRequest(handler, "2"); recorder.Code != http.StatusNoContent {
		t.Fatalf("delete status = %d, body = %s", recorder.Code, recorder.Body.String())
	}
	if recorder := deleteImageRequest(handler, "2"); recorder.Code != http.StatusNotFound {
		t.Fatalf("re-delete status = %d, want 404", recorder.Code)
	}
	if recorder := deleteImageRequest(handler, "abc"); recorder.Code != http.StatusBadRequest {
		t.Fatalf("invalid id status = %d, want 400", recorder.Code)
	}

	recorder := listImagesRequest(handler, "http://localhost/images")
	var images []models.GalleryImage
	if err := json.Unmarshal(recorder.Body.Bytes(), &images); err != nil {
		t.Fatalf("decode images: %v", err)
	}
	if len(images) != 2 {
		t.Fatalf("images after delete = %d, want 2", len(images))
	}
}

func TestDeleteAllImagesFlushesGallery(t *testing.T) {
	handler := galleryHandlerWithFrames(t, 3)

	recorder := flushImagesRequest(handler)
	if recorder.Code != http.StatusOK {
		t.Fatalf("flush status = %d, body = %s", recorder.Code, recorder.Body.String())
	}
	var body struct {
		Deleted int `json:"deleted"`
	}
	if err := json.Unmarshal(recorder.Body.Bytes(), &body); err != nil {
		t.Fatalf("decode flush body: %v", err)
	}
	if body.Deleted != 3 {
		t.Fatalf("deleted = %d, want 3", body.Deleted)
	}

	if recorder := flushImagesRequest(handler); recorder.Code != http.StatusOK {
		t.Fatalf("second flush status = %d, want 200", recorder.Code)
	}
	recorder = listImagesRequest(handler, "http://localhost/images")
	var images []models.GalleryImage
	if err := json.Unmarshal(recorder.Body.Bytes(), &images); err != nil {
		t.Fatalf("decode images: %v", err)
	}
	if len(images) != 0 {
		t.Fatalf("images after flush = %d, want 0", len(images))
	}
}
