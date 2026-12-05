package auth

const (
	AdminUsername    = "admin"
	AdminEmail       = "admin@dogan.local"
	AdminDisplayName = "Admin"

	// bcrypt hash of the default admin password "admin@dogan.local"
	AdminPasswordHash = "$2a$10$2/hjaoXyT9nbA/1d2XzBj.OVGsRtN/OVMEyqUo670vpwhpTb7Qp/K"

	DeviceUsername = "dogan"
	// bcrypt hash of DeviceUsername password; plaintext lives only in the Android APK constant.
	DevicePasswordHash = "$2a$10$qt/1alpm.0N27kwr6Vsd7ezpcF4FRCOv4SWZoYeak5Wgj4JN3vp02"
)
