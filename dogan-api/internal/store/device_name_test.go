package store

import (
	"path/filepath"
	"testing"
	"time"

	"github.com/dogan/dogan-server/internal/models"
)

func openTestStore(t *testing.T) *Store {
	t.Helper()
	dbPath := filepath.Join(t.TempDir(), "dogan.db")
	store, err := Open("file:"+filepath.ToSlash(dbPath), 0)
	if err != nil {
		t.Fatalf("Open: %v", err)
	}
	t.Cleanup(func() { _ = store.Close() })
	return store
}

func TestEnsureDeviceStoresPhoneNameAndNeverDowngrades(t *testing.T) {
	store := openTestStore(t)
	const deviceID = "59402a501c1022d0"

	// Legacy registration without a name creates the row keyed by the raw id.
	if err := store.EnsureDevice(deviceID, ""); err != nil {
		t.Fatalf("EnsureDevice empty name: %v", err)
	}
	// The phone then reports its real name (auth/register/telemetry).
	if err := store.EnsureDevice(deviceID, "  Galaxy A54  "); err != nil {
		t.Fatalf("EnsureDevice with name: %v", err)
	}
	name, err := store.GetDeviceName(deviceID)
	if err != nil {
		t.Fatalf("GetDeviceName: %v", err)
	}
	if name != "Galaxy A54" {
		t.Fatalf("device name = %q, want phone name", name)
	}

	// A later nameless registration must not overwrite the phone name.
	if err := store.EnsureDevice(deviceID, ""); err != nil {
		t.Fatalf("EnsureDevice empty again: %v", err)
	}
	name, _ = store.GetDeviceName(deviceID)
	if name != "Galaxy A54" {
		t.Fatalf("device name after empty ensure = %q, want kept phone name", name)
	}

	devices, err := store.ListDevices()
	if err != nil {
		t.Fatalf("ListDevices: %v", err)
	}
	if len(devices) != 1 || devices[0].Name != "Galaxy A54" || devices[0].ID != deviceID {
		t.Fatalf("ListDevices = %+v, want one named phone", devices)
	}
}

func TestSaveMetricsRenamesDeviceFromTelemetryName(t *testing.T) {
	store := openTestStore(t)
	const deviceID = "59402a501c1022d0"

	err := store.SaveMetrics(models.DeviceMetricsRecord{
		DeviceID:   deviceID,
		DeviceName: "Pixel 8",
		RecordedAt: time.Now().UTC(),
		ReceivedAt: time.Now().UTC(),
	})
	if err != nil {
		t.Fatalf("SaveMetrics: %v", err)
	}

	name, err := store.GetDeviceName(deviceID)
	if err != nil {
		t.Fatalf("GetDeviceName: %v", err)
	}
	if name != "Pixel 8" {
		t.Fatalf("device name = %q, want telemetry phone name", name)
	}
}
