<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import { captureDeviceFrame } from '@/services/api/capture'
import { deleteDevice } from '@/services/api/devices'
import { fetchLatestDeviceImage, revokeGalleryObjectUrls } from '@/services/api/gallery'
import { formatTehranDateTime } from '@/utils/tehranTime'
import { getErrorMessage } from '@/services/api/errors'
import { useSelectedDevice } from '@/composables/useSelectedDevice'
import type { Device, GalleryImage } from '@/types/api'

const POLL_MS = 5000
const EMPTY_MESSAGE =
  'No device registered yet. Open Dogan on an Android handset and sign in — it will appear here.'

const {
  devices,
  deviceId: selectedDeviceId,
  selectedDevice,
  loading,
  load: loadSelectedDevice,
  refreshDevices,
  setDevice,
} = useSelectedDevice()

const errorMessage = ref<string | null>(null)
const unpairingId = ref('')
const lastImage = ref<GalleryImage | null>(null)
const capturing = ref(false)
const captureMessage = ref<string | null>(null)

let pollTimer: ReturnType<typeof setInterval> | null = null
let imageRequest = 0

const onlineCount = computed(
  () => devices.value.filter((device) => device.status === 'online').length,
)

function statusClass(status: Device['status'] | undefined): string {
  if (status === 'online') return 'dot dot--live'
  if (status === 'offline') return 'dot dot--danger'
  return 'dot'
}

function statusLabel(status: Device['status'] | undefined): string {
  if (status === 'online') return 'Online'
  if (status === 'offline') return 'Offline'
  return 'Unknown'
}

function shortId(id: string): string {
  return id.length > 12 ? `${id.slice(0, 8)}…` : id
}

function formatPercent(value: number | undefined): string {
  return value === undefined || Number.isNaN(value) ? '—' : `${Math.round(value)}%`
}

function formatTemperature(value: number | undefined): string {
  return value === undefined || Number.isNaN(value) ? '—' : value.toFixed(1)
}

function formatLatency(value: number | undefined): string {
  if (value === undefined || Number.isNaN(value)) {
    return '—'
  }
  return `${Math.round(value)} ms`
}

function formatMode(value: string | undefined): string {
  if (!value) {
    return '—'
  }
  return value.charAt(0).toUpperCase() + value.slice(1)
}

function dash(value: string | undefined): string {
  return value?.trim() ? value : '—'
}

function stopPolling(): void {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function startPolling(): void {
  stopPolling()
  pollTimer = setInterval(() => {
    void refreshDevices()
    if (selectedDeviceId.value) {
      void loadLastImage(selectedDeviceId.value)
    }
  }, POLL_MS)
}

function clearLastImage(): void {
  if (lastImage.value) {
    revokeGalleryObjectUrls([lastImage.value])
    lastImage.value = null
  }
}

async function loadLastImage(deviceId: string): Promise<void> {
  const request = ++imageRequest
  if (!deviceId) {
    clearLastImage()
    return
  }
  try {
    const match = await fetchLatestDeviceImage(deviceId)
    if (request !== imageRequest) {
      if (match) {
        revokeGalleryObjectUrls([match])
      }
      return
    }
    clearLastImage()
    lastImage.value = match
  } catch {
    if (request === imageRequest) {
      clearLastImage()
    }
  }
}

async function captureNow(): Promise<void> {
  if (!selectedDeviceId.value || capturing.value) {
    return
  }
  capturing.value = true
  captureMessage.value = null
  errorMessage.value = null
  try {
    const response = await captureDeviceFrame(selectedDeviceId.value)
    captureMessage.value = `Capture requested at ${new Date(response.capturedAt).toLocaleTimeString()}.`
    await loadLastImage(selectedDeviceId.value)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to request a capture.')
  } finally {
    capturing.value = false
  }
}

async function refetch(): Promise<void> {
  await refreshDevices()
  if (selectedDeviceId.value) {
    await loadLastImage(selectedDeviceId.value)
  }
}

async function unpair(device: Device): Promise<void> {
  if (unpairingId.value) {
    return
  }
  const confirmed = window.confirm(`Unpair ${device.name || device.id}?`)
  if (!confirmed) {
    return
  }
  unpairingId.value = device.id
  errorMessage.value = null
  try {
    await deleteDevice(device.id)
    await refreshDevices()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to unpair device.')
  } finally {
    unpairingId.value = ''
  }
}

function selectDevice(device: Device): void {
  void setDevice(device.id)
}

watch(selectedDeviceId, (id) => {
  captureMessage.value = null
  void loadLastImage(id)
})

onMounted(async () => {
  await loadSelectedDevice()
  startPolling()
})

onUnmounted(() => {
  stopPolling()
  imageRequest += 1
  clearLastImage()
})
</script>

<template>
  <AppLayout
    title="Device"
    kicker="operations / 01"
    subtitle="Select a unit, review its latest capture and read the last known field state."
    :scrollable="false"
  >
    <template #actions>
      <span class="pill">
        <span class="dot dot--live" aria-hidden="true" />
        {{ onlineCount }}/{{ devices.length }} online
      </span>
      <button type="button" class="btn btn--ghost cursor-pointer" @click="refetch">
        <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M20 11a8 8 0 1 0-.7 4.3M20 5v6h-6" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        Refresh
      </button>
    </template>

    <div class="cockpit">
      <ErrorAlert v-if="errorMessage" title="Device unavailable" :message="errorMessage" />

      <div v-if="loading" class="loading-line">
        <span class="dot dot--accent" aria-hidden="true" />
        Loading device registry…
      </div>

      <div v-else-if="devices.length === 0" class="empty">
        <span class="empty__mark" aria-hidden="true">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
            <rect x="7" y="2.5" width="10" height="19" rx="2" stroke="currentColor" stroke-width="1.7" />
            <path d="M10 5.5h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </svg>
        </span>
        <p>{{ EMPTY_MESSAGE }}</p>
      </div>

      <template v-else>
        <div class="device-strip" role="list">
          <button
            v-for="device in devices"
            :key="device.id"
            type="button"
            role="listitem"
            class="device-chip"
            :class="{ 'is-selected': device.id === selectedDeviceId }"
            @click="selectDevice(device)"
          >
            <span :class="statusClass(device.status)" aria-hidden="true" />
            <span class="device-chip__name">{{ device.name || 'Unnamed unit' }}</span>
            <span class="device-chip__id mono">{{ shortId(device.id) }}</span>
            <span class="device-chip__battery mono">{{ formatPercent(device.batteryPercent) }}</span>
          </button>
          <span class="device-strip__meta mono">auto-refresh 5s</span>
        </div>

        <div class="cockpit-grid">
          <section class="panel cockpit-camera">
            <div class="panel-head">
              <div class="panel-head__main min-w-0">
                <span class="dot dot--accent" aria-hidden="true" />
                <span class="panel-label">Camera</span>
                <span class="truncate text-[0.8125rem] text-[var(--text)]">
                  {{ selectedDevice?.name || 'Selected device' }}
                </span>
              </div>
              <div class="flex items-center gap-1.5">
                <span v-if="lastImage" class="panel-meta">
                  {{ formatTehranDateTime(lastImage.capturedAt) }}
                </span>
                <button
                  type="button"
                  class="btn btn--primary btn--sm cursor-pointer"
                  :disabled="!selectedDevice || capturing"
                  @click="captureNow"
                >
                  {{ capturing ? 'Capturing…' : 'Capture now' }}
                </button>
                <button
                  v-if="selectedDevice"
                  type="button"
                  class="btn btn--danger btn--sm cursor-pointer"
                  :disabled="unpairingId === selectedDevice.id"
                  @click="unpair(selectedDevice)"
                >
                  {{ unpairingId === selectedDevice.id ? 'Unpairing…' : 'Unpair' }}
                </button>
              </div>
            </div>
            <div class="capture-body">
              <img
                v-if="lastImage"
                class="capture-image"
                :src="lastImage.url"
                :alt="`Last camera image for ${selectedDevice?.name ?? selectedDeviceId}`"
              />
              <p v-else class="p-4 text-center text-xs text-[var(--muted)]">
                No image received yet. Press Capture now to request one.
              </p>
            </div>
            <p
              v-if="captureMessage"
              class="border-t border-[var(--border)] bg-[var(--live-soft)] px-3 py-2 font-mono text-[0.6875rem] text-[var(--live)]"
            >
              {{ captureMessage }}
            </p>
          </section>

          <div class="cockpit-side">
            <section class="panel panel--flush">
              <div class="panel-head">
                <div class="panel-head__main">
                  <span class="panel-label">Telemetry</span>
                </div>
                <span class="panel-meta">{{ statusLabel(selectedDevice?.status) }}</span>
              </div>
              <div class="telemetry-grid">
                <div class="stat">
                  <p class="stat__label">Battery</p>
                  <p class="stat__value">{{ formatPercent(selectedDevice?.batteryPercent) }}</p>
                </div>
                <div class="stat">
                  <p class="stat__label">Temperature</p>
                  <p class="stat__value">
                    {{ formatTemperature(selectedDevice?.temperatureCelsius) }}<small>°C</small>
                  </p>
                </div>
                <div class="stat">
                  <p class="stat__label">Latency</p>
                  <p class="stat__value">{{ formatLatency(selectedDevice?.latencyMs) }}</p>
                </div>
                <div class="stat">
                  <p class="stat__label">Mode</p>
                  <p class="stat__value !text-[0.95rem]">{{ formatMode(selectedDevice?.mode) }}</p>
                </div>
                <div class="stat col-span-2">
                  <p class="stat__label">Location</p>
                  <p class="stat__value !text-[0.95rem] truncate">{{ dash(selectedDevice?.location) }}</p>
                </div>
                <div class="stat col-span-2">
                  <p class="stat__label">Last update</p>
                  <p class="stat__value !text-[0.8rem]">{{ formatTehranDateTime(selectedDevice?.lastUpdate) }}</p>
                </div>
              </div>
            </section>
          </div>
        </div>
      </template>
    </div>
  </AppLayout>
</template>

<style scoped>
.cockpit {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  height: 100%;
  min-height: 0;
  overflow-y: auto;
  padding-bottom: 0.25rem;
}

.device-strip {
  display: flex;
  align-items: stretch;
  gap: 0.4rem;
  overflow-x: auto;
  padding-bottom: 0.15rem;
}

.device-chip {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-shrink: 0;
  padding: 0.5rem 0.7rem;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface-inset);
  color: var(--muted);
  font-family: var(--font-sans);
  font-size: 0.78rem;
  cursor: pointer;
  transition:
    border-color 0.16s ease,
    background 0.16s ease,
    color 0.16s ease;
}

.device-chip:hover {
  border-color: var(--border-strong);
  color: var(--text);
}

.device-chip.is-selected {
  border-color: var(--accent-line);
  background: var(--accent-soft);
  color: var(--text);
}

.device-chip__name {
  font-weight: 500;
}

.device-chip__id {
  font-size: 0.625rem;
  color: var(--faint);
}

.device-chip__battery {
  font-size: 0.625rem;
  padding-left: 0.45rem;
  border-left: 1px solid var(--border);
  color: var(--muted);
}

.device-strip__meta {
  margin-left: auto;
  align-self: center;
  flex-shrink: 0;
  padding-left: 0.5rem;
  font-size: 0.5625rem;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--faint);
}

.cockpit-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(19rem, 1fr);
  gap: 0.75rem;
  flex: 1;
  min-height: 0;
}

.cockpit-camera {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.cockpit-side {
  display: grid;
  grid-template-rows: auto;
  gap: 0.75rem;
  min-height: 0;
}

.telemetry-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.4rem;
  padding: 0.6rem;
}

.capture-body {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 0;
  flex: 1;
  overflow: hidden;
  background: var(--surface-inset);
}

.capture-image {
  width: 100%;
  height: 100%;
  min-height: 0;
  object-fit: contain;
}

@media (max-width: 1180px) {
  .cockpit-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .cockpit-camera {
    min-height: 52vh;
  }

  .cockpit-side {
    grid-template-rows: auto;
  }
}
</style>
