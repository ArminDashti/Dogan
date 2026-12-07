<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import CameraPanel from '@/components/CameraPanel.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import { useSelectedDevice } from '@/composables/useSelectedDevice'

type ConnectionState = 'idle' | 'connecting' | 'live' | 'error'
type StreamMode = 'hls' | 'webrtc'

const { deviceId, deviceName, loading: loadingDevices, load: loadDevice } = useSelectedDevice()

const panel = ref<InstanceType<typeof CameraPanel> | null>(null)
const connectionState = ref<ConnectionState>('idle')
const protocol = ref<StreamMode>('hls')
const capturing = ref(false)

const statusLabel = computed(() => {
  switch (connectionState.value) {
    case 'connecting':
      return `Connecting via ${protocol.value === 'hls' ? 'HLS' : 'WebRTC'}…`
    case 'live':
      return 'Live'
    case 'error':
      return 'Connection failed'
    default:
      return 'Stopped'
  }
})

const statusPillClass = computed(() => {
  if (connectionState.value === 'live' || connectionState.value === 'connecting') return 'pill pill--signal'
  if (connectionState.value === 'error') return 'pill pill--danger'
  return 'pill'
})

const canPlay = computed(
  () => Boolean(deviceId.value) && connectionState.value !== 'connecting' && connectionState.value !== 'live',
)
const canStop = computed(
  () => connectionState.value === 'live' || connectionState.value === 'connecting',
)
const canCapture = computed(() => connectionState.value === 'live' && !capturing.value)
const canChangeProtocol = computed(
  () => connectionState.value !== 'connecting' && connectionState.value !== 'live',
)

function selectProtocol(mode: StreamMode): void {
  protocol.value = mode
  panel.value?.setMode(mode)
}

function play(): void {
  void panel.value?.play()
}

function stop(): void {
  void panel.value?.stop()
}

async function capture(): Promise<void> {
  if (!canCapture.value) {
    return
  }
  capturing.value = true
  try {
    await panel.value?.capture()
  } finally {
    capturing.value = false
  }
}

onMounted(async () => {
  await loadDevice()
})
</script>

<template>
  <AppLayout
    title="Stream"
    kicker="operations / 02"
    subtitle="Live MediaMTX feed from the selected device, with WebRTC and HLS transports."
    :scrollable="false"
  >
    <div class="stream-shell">
      <div class="min-h-0 flex flex-col gap-3">
        <ErrorAlert
          v-if="!loadingDevices && !deviceId"
          title="No device"
          message="Select a device in Settings to start the stream."
        />

        <div
          v-if="!loadingDevices && !deviceId"
          class="empty flex-1"
        >
          <span class="empty__mark" aria-hidden="true">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
              <path d="M5 5l12 7-12 7V5Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
            </svg>
          </span>
          <p>No registered devices yet.</p>
          <p class="max-w-[42ch] text-xs">
            Connect the Dogan Android app so a handset reports in — no seed script or mock API
            needed.
          </p>
        </div>

        <div v-else class="stream-video min-h-0 flex-1">
          <CameraPanel
            ref="panel"
            fill
            hide-controls
            :device-id="deviceId"
            :device-name="deviceName"
            @connection-state-change="connectionState = $event"
          />
        </div>
      </div>

      <aside class="panel stream-dock" aria-label="Streaming controls">
        <div class="panel-head">
          <div class="panel-head__main">
            <span class="panel-label">Stream control</span>
          </div>
          <span :class="statusPillClass">
            <span
              class="dot"
              :class="{
                'dot--signal': connectionState === 'live' || connectionState === 'connecting',
                'dot--danger': connectionState === 'error',
              }"
              aria-hidden="true"
            />
            {{ statusLabel }}
          </span>
        </div>

        <div class="flex flex-1 flex-col gap-5 p-3.5">
          <div>
            <p class="panel-label">Device</p>
            <p class="mt-1 truncate text-sm font-medium text-[var(--text)]">
              {{ loadingDevices ? 'Loading…' : deviceName || 'No device selected' }}
            </p>
          </div>

          <div>
            <p class="panel-label mb-2">Transport</p>
            <div class="seg w-full" role="group" aria-label="Stream protocol">
              <button
                type="button"
                class="seg__option flex-1"
                :class="{ 'is-active': protocol === 'hls' }"
                :disabled="!canChangeProtocol"
                @click="selectProtocol('hls')"
              >
                HLS
              </button>
              <button
                type="button"
                class="seg__option flex-1"
                :class="{ 'is-active': protocol === 'webrtc' }"
                :disabled="!canChangeProtocol"
                @click="selectProtocol('webrtc')"
              >
                WebRTC
              </button>
            </div>
            <p class="mt-2 text-[0.6875rem] leading-relaxed text-[var(--faint)]">
              {{
                protocol === 'hls'
                  ? 'Broad compatibility, a few seconds behind.'
                  : 'Lowest delay, needs a reachable WHEP host.'
              }}
            </p>
          </div>

          <div class="grid grid-cols-2 gap-2">
            <button
              type="button"
              class="btn btn--primary col-span-2 cursor-pointer"
              :disabled="!canPlay"
              @click="play"
            >
              <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <path d="M5 5l12 7-12 7V5Z" fill="currentColor" />
              </svg>
              Start feed
            </button>
            <button
              type="button"
              class="btn btn--subtle cursor-pointer"
              :disabled="!canStop"
              @click="stop"
            >
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <rect x="6" y="6" width="12" height="12" rx="1" fill="currentColor" />
              </svg>
              Stop
            </button>
            <button
              type="button"
              class="btn btn--ghost cursor-pointer"
              :disabled="!canCapture"
              @click="capture"
            >
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <path d="M4 7h4l2-2h4l2 2h4v12H4V7Z" stroke="currentColor" stroke-width="1.7" />
                <circle cx="12" cy="13" r="3" stroke="currentColor" stroke-width="1.7" />
              </svg>
              {{ capturing ? '…' : 'Capture' }}
            </button>
          </div>

          <div class="stream-readout">
            <div class="flex items-center justify-between">
              <span>Connection</span>
              <strong>{{ statusLabel }}</strong>
            </div>
            <div class="flex items-center justify-between">
              <span>Transport</span>
              <strong>{{ protocol.toUpperCase() }}</strong>
            </div>
            <div class="flex items-center justify-between">
              <span>Capture</span>
              <strong>{{ connectionState === 'live' ? 'Armed' : 'Locked' }}</strong>
            </div>
          </div>
        </div>

        <p class="border-t border-[var(--border)] px-3.5 py-2.5 font-mono text-[0.5625rem] uppercase tracking-[0.1em] text-[var(--faint)]">
          Capture is available while the feed is live.
        </p>
      </aside>
    </div>
  </AppLayout>
</template>

<style scoped>
.stream-shell {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 18rem;
  gap: 0.75rem;
  align-items: stretch;
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.stream-video {
  min-width: 0;
}

.stream-dock {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.stream-readout {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  padding: 0.7rem 0.8rem;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface-inset);
  font-family: var(--font-mono);
  font-size: 0.625rem;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--faint);
}

.stream-readout strong {
  font-weight: 500;
  color: var(--muted);
}

@media (max-width: 1100px) {
  .stream-shell {
    grid-template-columns: minmax(0, 1fr);
    grid-auto-rows: min-content;
  }

  .stream-video {
    min-height: 52vh;
  }
}
</style>
