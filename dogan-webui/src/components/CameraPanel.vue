<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import { captureDeviceFrame } from '@/services/api/capture'
import { fetchStreamCredentials } from '@/services/api/stream'
import { getErrorMessage } from '@/services/api/errors'
import { connectHls } from '@/services/streaming/hls'
import {
  connectWhep,
  formatStreamError,
  preflightStreamUrl,
} from '@/services/streaming/whep'
import type { StreamResponse } from '@/types/api'

export type ConnectionState = 'idle' | 'connecting' | 'live' | 'error'

type StreamMode = 'webrtc' | 'hls'

interface PlayerSession {
  stop(): Promise<void>
}

const props = defineProps<{
  deviceId: string
  deviceName?: string
  fill?: boolean
  hideControls?: boolean
}>()

const emit = defineEmits<{
  connectionStateChange: [state: ConnectionState]
  captureSuccess: [message: string]
  error: [message: string]
}>()

const connectionState = ref<ConnectionState>('idle')
const loadingStream = ref(false)
const capturing = ref(false)
const captureMessage = ref<string | null>(null)
const errorMessage = ref<string | null>(null)
const streamMode = ref<StreamMode>('hls')
const credentials = ref<StreamResponse | null>(null)
const videoElement = ref<HTMLVideoElement | null>(null)

let player: PlayerSession | null = null
let connectionGeneration = 0

const statusLabel = computed(() => {
  switch (connectionState.value) {
    case 'connecting':
      return `Connecting via ${streamMode.value === 'hls' ? 'HLS' : 'WebRTC'}…`
    case 'live':
      return 'Live'
    case 'error':
      return 'Connection failed'
    default:
      return loadingStream.value ? 'Loading stream…' : 'Not connected'
  }
})

const canPlay = computed(
  () => Boolean(props.deviceId) && connectionState.value !== 'connecting' && connectionState.value !== 'live',
)
const canStop = computed(() => connectionState.value === 'live' || connectionState.value === 'connecting')
const canCapture = computed(() => Boolean(props.deviceId) && connectionState.value === 'live' && !capturing.value)
const canToggleMode = computed(
  () => connectionState.value !== 'connecting' && connectionState.value !== 'live',
)
const modeLabel = computed(() => (streamMode.value === 'webrtc' ? 'WebRTC' : 'HLS'))

function clearVideo(): void {
  const element = videoElement.value
  if (!element) {
    return
  }
  element.pause()
  if (element.srcObject instanceof MediaStream) {
    element.srcObject.getTracks().forEach((track) => track.stop())
    element.srcObject = null
  }
  element.removeAttribute('src')
  element.load()
}

async function teardownPlayer(): Promise<void> {
  const session = player
  player = null
  if (session) {
    await session.stop()
  }
  clearVideo()
}

function markLive(): void {
  if (connectionState.value === 'connecting') {
    connectionState.value = 'live'
    emit('connectionStateChange', connectionState.value)
  }
}

function reportStreamError(error: Error): void {
  if (connectionState.value === 'idle') {
    return
  }
  const url = credentials.value?.hlsUrl ?? credentials.value?.whepUrl ?? credentials.value?.url ?? ''
  const message = formatStreamError(error, url)
  connectionState.value = 'error'
  errorMessage.value = message
  emit('connectionStateChange', connectionState.value)
  emit('error', message)
}

async function connectSession(
  streamCredentials: StreamResponse,
  mode: StreamMode,
): Promise<PlayerSession> {
  const element = videoElement.value
  if (!element) {
    throw new Error('The video element is unavailable.')
  }

  if (mode === 'hls') {
    if (!streamCredentials.hlsUrl) {
      throw new Error('The API did not provide an HLS URL for this device.')
    }
    return connectHls({
      hlsUrl: streamCredentials.hlsUrl,
      token: streamCredentials.token,
      videoElement: element,
      onLive: markLive,
      onError: reportStreamError,
    })
  }

  const whepUrl = streamCredentials.whepUrl || streamCredentials.url
  const urlBlock = preflightStreamUrl(whepUrl)
  if (urlBlock) {
    throw new Error(urlBlock)
  }
  return connectWhep({
    whepUrl,
    token: streamCredentials.token,
    iceServers: streamCredentials.iceServers,
    videoElement: element,
    onLive: markLive,
    onError: reportStreamError,
  })
}

async function disconnectStream(): Promise<void> {
  connectionGeneration += 1
  await teardownPlayer()
  credentials.value = null
  if (connectionState.value !== 'idle') {
    connectionState.value = 'idle'
    emit('connectionStateChange', connectionState.value)
  }
}

async function playStream(): Promise<void> {
  if (!props.deviceId || connectionState.value === 'connecting' || connectionState.value === 'live') {
    return
  }

  const generation = ++connectionGeneration
  loadingStream.value = true
  errorMessage.value = null
  captureMessage.value = null
  connectionState.value = 'connecting'
  emit('connectionStateChange', connectionState.value)

  try {
    await teardownPlayer()

    const streamCredentials = await fetchStreamCredentials(props.deviceId)
    if (generation !== connectionGeneration) {
      return
    }
    credentials.value = streamCredentials

    const session = await connectSession(streamCredentials, streamMode.value)

    if (generation !== connectionGeneration) {
      await session.stop()
      return
    }
    player = session
  } catch (error) {
    if (generation !== connectionGeneration) {
      return
    }
    connectionState.value = 'error'
    emit('connectionStateChange', connectionState.value)
    const message = credentials.value
      ? formatStreamError(
          error,
          streamMode.value === 'hls'
            ? credentials.value.hlsUrl || credentials.value.whepUrl || credentials.value.url
            : credentials.value.whepUrl || credentials.value.url,
        )
      : getErrorMessage(error, 'Unable to fetch stream credentials from the API.')
    errorMessage.value = message
    emit('error', message)
    await teardownPlayer()
  } finally {
    if (generation === connectionGeneration) {
      loadingStream.value = false
    }
  }
}

async function stopStream(): Promise<void> {
  errorMessage.value = null
  await disconnectStream()
}

function toggleStreamMode(): void {
  if (!canToggleMode.value) {
    return
  }
  streamMode.value = streamMode.value === 'webrtc' ? 'hls' : 'webrtc'
}

function setStreamMode(mode: StreamMode): void {
  if (!canToggleMode.value) {
    return
  }
  streamMode.value = mode
}

async function captureFrame(): Promise<void> {
  if (!canCapture.value) {
    return
  }

  capturing.value = true
  errorMessage.value = null
  captureMessage.value = null

  try {
    const response = await captureDeviceFrame(props.deviceId)
    const message = `Frame captured at ${new Date(response.capturedAt).toLocaleTimeString()}.`
    captureMessage.value = message
    emit('captureSuccess', message)
  } catch (error) {
    const message = getErrorMessage(error, 'Unable to capture frame.')
    errorMessage.value = message
    emit('error', message)
  } finally {
    capturing.value = false
  }
}

watch(
  () => props.deviceId,
  async (newId, oldId) => {
    if (newId !== oldId) {
      captureMessage.value = null
      errorMessage.value = null
      await disconnectStream()
    }
  },
)

onUnmounted(() => {
  void disconnectStream()
})

defineExpose({
  play: playStream,
  stop: stopStream,
  capture: captureFrame,
  setMode: setStreamMode,
  state: connectionState,
  mode: streamMode,
  canPlay,
  canStop,
  canCapture,
  statusLabel,
})
</script>

<template>
  <section class="panel panel--flush flex h-full min-h-0 flex-col" aria-label="Camera feed">
    <div
      class="video-stage"
      :class="fill ? 'min-h-0 flex-1' : 'aspect-video'"
    >
      <video
        ref="videoElement"
        class="absolute inset-0 z-[1] h-full w-full object-cover"
        autoplay
        muted
        playsinline
      />

      <div
        v-if="connectionState === 'live'"
        class="absolute inset-x-0 top-0 z-[2] flex items-center justify-between gap-3 p-2.5"
      >
        <span class="pill pill--live">
          <span class="dot dot--live" aria-hidden="true" />
          Live · {{ modeLabel }}
        </span>
        <span class="mono max-w-[55%] truncate text-[0.625rem] text-white/60">
          {{ deviceName || '—' }}
        </span>
      </div>

      <div
        v-else
        class="absolute inset-0 z-[2] flex flex-col items-center justify-center gap-3 px-6 text-center"
      >
        <span class="stage-reticle" aria-hidden="true">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="3.2" stroke="currentColor" stroke-width="1.5" />
            <path
              d="M12 3v4M12 17v4M3 12h4M17 12h4"
              stroke="currentColor"
              stroke-width="1.5"
              stroke-linecap="round"
            />
          </svg>
        </span>
        <p class="text-[0.95rem] font-medium text-white/85">{{ statusLabel }}</p>
        <p class="max-w-[34ch] text-xs leading-relaxed text-white/45">
          {{
            deviceId
              ? `Press play to start the feed from ${deviceName || 'the selected device'}.`
              : 'No device selected.'
          }}
        </p>
        <span
          v-if="connectionState === 'error'"
          class="pill pill--danger mt-1"
        >
          <span class="dot dot--danger" aria-hidden="true" />
          Stream error
        </span>
      </div>

      <span v-if="connectionState === 'connecting'" class="scan-line" aria-hidden="true" />
    </div>

    <div v-if="!hideControls" class="flex flex-wrap items-center gap-1.5 border-t border-[var(--border)] p-2.5">
      <button
        type="button"
        class="btn btn--primary btn--sm cursor-pointer"
        :disabled="!canPlay"
        @click="playStream"
      >
        <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M6 4.5l13 7.5-13 7.5V4.5Z" fill="currentColor" />
        </svg>
        Play
      </button>
      <button
        type="button"
        class="btn btn--subtle btn--sm cursor-pointer"
        :disabled="!canStop"
        @click="stopStream"
      >
        <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <rect x="6" y="6" width="12" height="12" rx="1" fill="currentColor" />
        </svg>
        Stop
      </button>
      <button
        type="button"
        class="btn btn--ghost btn--sm cursor-pointer"
        :disabled="!canToggleMode"
        :title="`Switch to ${streamMode === 'webrtc' ? 'HLS' : 'WebRTC'}`"
        @click="toggleStreamMode"
      >
        {{ modeLabel }}
      </button>
      <button
        type="button"
        class="btn btn--ghost btn--sm cursor-pointer"
        :disabled="!canCapture"
        @click="captureFrame"
      >
        <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M4 7h4l2-2h4l2 2h4v12H4V7Z" stroke="currentColor" stroke-width="1.7" />
          <circle cx="12" cy="13" r="3" stroke="currentColor" stroke-width="1.7" />
        </svg>
        {{ capturing ? 'Capturing…' : 'Capture' }}
      </button>
    </div>

    <p
      v-if="captureMessage"
      class="border-t border-[var(--border)] bg-[var(--live-soft)] px-3 py-2 font-mono text-[0.6875rem] text-[var(--live)]"
    >
      {{ captureMessage }}
    </p>
    <p
      v-if="errorMessage"
      class="border-t border-[var(--border)] bg-[var(--danger-soft)] px-3 py-2 font-mono text-[0.6875rem] text-[var(--danger)]"
    >
      {{ errorMessage }}
    </p>
  </section>
</template>

<style scoped>
.stage-reticle {
  display: grid;
  place-items: center;
  width: 2.6rem;
  height: 2.6rem;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: var(--radius);
  color: rgba(255, 255, 255, 0.5);
}
</style>
