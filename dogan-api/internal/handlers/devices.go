package handlers

import (
	"errors"
	"net/http"

	"github.com/dogan/dogan-server/internal/models"
	"github.com/dogan/dogan-server/internal/store"
	"github.com/gin-gonic/gin"
)

type DevicesHandler struct {
	deviceStore store.DeviceStore
}

func NewDevicesHandler(deviceStore store.DeviceStore) *DevicesHandler {
	return &DevicesHandler{deviceStore: deviceStore}
}

func (handler *DevicesHandler) ListDevices(context *gin.Context) {
	devices, err := handler.deviceStore.ListDevices()
	if err != nil {
		context.JSON(http.StatusInternalServerError, models.ErrorResponse{Error: "failed to list devices"})
		return
	}

	context.JSON(http.StatusOK, devices)
}

func (handler *DevicesHandler) DeleteDevice(context *gin.Context) {
	deviceID := context.Param("id")
	if deviceID == "" {
		context.JSON(http.StatusBadRequest, models.ErrorResponse{Error: "device id is required"})
		return
	}

	if err := handler.deviceStore.DeleteDevice(deviceID); err != nil {
		if errors.Is(err, store.ErrDeviceNotFound) {
			context.JSON(http.StatusNotFound, models.ErrorResponse{Error: "device not found"})
			return
		}
		context.JSON(http.StatusInternalServerError, models.ErrorResponse{Error: "failed to delete device"})
		return
	}

	context.Status(http.StatusNoContent)
}
