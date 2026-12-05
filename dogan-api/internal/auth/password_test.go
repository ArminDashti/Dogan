package auth

import "testing"

func TestAdminCredentials(t *testing.T) {
	if AdminEmail != "admin@dogan.local" {
		t.Fatalf("expected AdminEmail to be admin@dogan.local, got %q", AdminEmail)
	}
	if !VerifyAdminCredentials("admin", "admin@dogan.local") {
		t.Fatal("expected admin/admin@dogan.local to verify")
	}
	if !VerifyAdminCredentials(LoginIdentifier(AdminEmail), "admin@dogan.local") {
		t.Fatal("expected admin@dogan.local/admin@dogan.local to verify via login identifier")
	}
	if VerifyAdminCredentials("admin", "admin") {
		t.Fatal("old admin/admin credentials should not verify")
	}
	if VerifyAdminCredentials("armin", "dogan123") {
		t.Fatal("old credentials should not verify")
	}
	if VerifyAdminCredentials(DeviceUsername, "Kp7#mQv2$nLx9wRd4!bT") {
		t.Fatal("device account must not pass the web admin check")
	}
	if !VerifyDeviceCredentials(DeviceUsername, "Kp7#mQv2$nLx9wRd4!bT") {
		t.Fatal("expected dogan device password to verify")
	}
	if VerifyDeviceCredentials(AdminUsername, "admin@dogan.local") {
		t.Fatal("admin must not pass the device check")
	}
}
