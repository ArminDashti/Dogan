package router

import (
	"log"
	"time"

	"github.com/dogan/dogan-server/internal/auth"
	"github.com/dogan/dogan-server/internal/config"
	"github.com/dogan/dogan-server/internal/cvclient"
	"github.com/dogan/dogan-server/internal/handlers"
	"github.com/dogan/dogan-server/internal/middleware"
	"github.com/dogan/dogan-server/internal/store"
	"github.com/gin-contrib/cors"
	"github.com/gin-gonic/gin"
)

func New(applicationConfig config.Config) *gin.Engine {
	engine := gin.New()
	engine.Use(gin.Logger(), gin.Recovery())
	engine.Use(cors.New(cors.Config{
		AllowOrigins:  applicationConfig.CORSAllowedOrigins,
		AllowMethods:  []string{"GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"},
		AllowHeaders:  []string{"Origin", "Content-Type", "Authorization", "Accept"},
		ExposeHeaders: []string{"Content-Length"},
		MaxAge:        12 * time.Hour,
	}))

	dataStore, err := store.Open(applicationConfig.DatabaseURL, applicationConfig.RetentionPeriod)
	if err != nil {
		log.Fatalf("failed to open database: %v", err)
	}

	retentionCleaner := store.NewRetentionCleaner(
		dataStore,
		applicationConfig.FramesDir,
		applicationConfig.RetentionPeriod,
	)
	retentionCleaner.Start()

	tokenIssuer := auth.NewTokenIssuer(applicationConfig.JWTSecret, applicationConfig.TokenTTL)

	authHandler := handlers.NewAuthHandler(
		tokenIssuer,
		dataStore,
		dataStore,
		applicationConfig.EmbeddedAPIToken,
		applicationConfig.DeviceAPIKey,
		applicationConfig.TokenTTL,
	)
	deviceRegisterHandler := handlers.NewDeviceRegisterHandler(dataStore)
	endpointsHandler := handlers.NewEndpointsHandler()
	cvClient := cvclient.New(applicationConfig.CVURL)
	frameHandler := handlers.NewFrameHandler(dataStore, applicationConfig.FramesDir)
	deviceMetricsHandler := handlers.NewDeviceMetricsHandler(dataStore)
	visionHandler := handlers.NewVisionHandler(cvClient, dataStore, dataStore)
	telemetryHandler := handlers.NewTelemetryHandler(dataStore, dataStore, visionHandler, applicationConfig.FramesDir)
	actionsHandler := handlers.NewActionsHandler(dataStore)
	settingsHandler := handlers.NewSettingsHandler(dataStore)
	soundsHandler := handlers.NewSoundsHandler(applicationConfig.SoundsDir)
	diagnosticAudioHandler := handlers.NewDiagnosticAudioHandler(dataStore, applicationConfig.AudioDir)
	healthHandler := handlers.NewHealthHandler()
	devicesHandler := handlers.NewDevicesHandler(dataStore)
	devicesWebHandler := handlers.NewDevicesWebHandler(dataStore, dataStore, dataStore, dataStore)

	api := engine.Group("/dogan/api/v1")
	{
		api.POST("/auth", authHandler.Authenticate)
		api.POST("/auth/login", authHandler.WebLogin)
		api.GET("/endpoints", endpointsHandler.ListEndpoints)
		api.GET("/health", healthHandler.GetHealth)

		protected := api.Group("/")
		protected.Use(middleware.RequireBearerToken(tokenIssuer, applicationConfig.EmbeddedAPIToken))
		{
			protected.GET("/auth/me", authHandler.CurrentUser)
			protected.GET("/auth/login-logs", authHandler.ListLoginLogs)
			protected.POST("/auth/logout", authHandler.Logout)
			protected.GET("/last-frame", frameHandler.GetLastFrame)
			protected.GET("/frame/image", frameHandler.GetFrameImage)
			protected.POST("/frame", frameHandler.SubmitFrame)
			protected.POST("/devices/register", deviceRegisterHandler.Register)
			protected.POST("/telemetry", telemetryHandler.SubmitTelemetry)
			protected.POST("/vision/analyze", visionHandler.Analyze)
			protected.GET("/vision/latest", visionHandler.GetLatest)
			protected.GET("/device-metrics", deviceMetricsHandler.GetLatestMetrics)
			protected.POST("/device-metrics", deviceMetricsHandler.SubmitMetrics)
			protected.POST("/actions", actionsHandler.CreateAction)
			protected.GET("/actions/pending", actionsHandler.GetPendingActions)
			protected.PUT("/actions/:id/ack", actionsHandler.AcknowledgeAction)
			protected.GET("/settings", settingsHandler.GetSettings)
			protected.PUT("/settings", settingsHandler.UpsertSetting)
			protected.PATCH("/settings", settingsHandler.PatchWebSettings)
			protected.GET("/sounds", soundsHandler.ListSounds)
			protected.GET("/sounds/:id", soundsHandler.GetSound)
			protected.POST("/diagnostic-audio", diagnosticAudioHandler.SubmitDiagnosticAudio)
			protected.GET("/devices", devicesHandler.ListDevices)
			protected.DELETE("/devices/:id", devicesHandler.DeleteDevice)
			protected.GET("/devices/:id/telemetry", devicesWebHandler.GetDeviceTelemetry)
			protected.GET("/devices/:id/metrics", devicesWebHandler.GetDeviceMetrics)
			protected.POST("/devices/:id/capture", devicesWebHandler.CaptureDeviceFrame)
			protected.GET("/devices/:id/last-image", devicesWebHandler.GetDeviceLastImage)
			protected.GET("/images", devicesWebHandler.ListImages)
			protected.DELETE("/images", devicesWebHandler.DeleteAllImages)
			protected.GET("/images/:id/thumbnail", devicesWebHandler.GetImageThumbnail)
			protected.GET("/images/:id", devicesWebHandler.GetImage)
			protected.DELETE("/images/:id", devicesWebHandler.DeleteImage)
		}
	}

	return engine
}
