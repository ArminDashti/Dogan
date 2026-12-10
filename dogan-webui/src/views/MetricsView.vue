<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import MetricChart from '@/components/MetricChart.vue'
import { useSelectedDevice } from '@/composables/useSelectedDevice'
import { fetchDeviceMetrics } from '@/services/api/metrics'
import { getErrorMessage, isApiError } from '@/services/api/errors'
import {
  formatTehranDayLabel,
  formatTehranDateTime,
  tehranDateKey,
  tehranHourOfDay,
  tehranTodayKey,
  tehranYesterdayKey,
} from '@/utils/tehranTime'
import type { DeviceMetrics, MetricReading } from '@/types/api'
import type { ChartPoint } from '@/types/api'

const REFRESH_MS = 60_000
const BUCKET_SECONDS = 900

interface MetricDefinition {
  key: string
  title: string
  shortTitle?: string
  unit?: string
  min?: number
  max?: number
  colorByNetwork?: boolean
  emptyMessage?: string
  value: (reading: MetricReading) => number
  valid: (value: number) => boolean
  format?: (value: number) => string
}

const METRICS: MetricDefinition[] = [
  {
    key: 'battery',
    title: 'Battery',
    unit: 'Charge level',
    min: 0,
    max: 100,
    value: (reading) => reading.batteryPercent,
    valid: (value) => value > 0,
    format: (value) => `${value.toFixed(0)}%`,
  },
  {
    key: 'battery-temperature',
    title: 'Battery temperature',
    shortTitle: 'Battery °C',
    unit: '°C',
    value: (reading) => reading.batteryTemperatureCelsius,
    valid: (value) => value > 0,
    format: (value) => `${value.toFixed(1)}°`,
  },
  {
    key: 'noise',
    title: 'Noise',
    unit: 'Cabin level, dB',
    value: (reading) => reading.noiseDb,
    valid: (value) => Number.isFinite(value) && value !== 0,
    format: (value) => `${value.toFixed(0)} dB`,
  },
  {
    key: 'jolt',
    title: 'Jolt',
    unit: 'm/s²',
    value: (reading) => reading.jolt,
    valid: (value) => Number.isFinite(value),
    format: (value) => value.toFixed(2),
  },
  {
    key: 'signal-1',
    title: 'Signal SIM 1',
    shortTitle: 'SIM 1 signal',
    unit: 'dBm',
    min: -120,
    max: -40,
    colorByNetwork: true,
    value: (reading) => reading.sim1SignalDbm || reading.signalStrength,
    valid: (value) => value < 0,
    format: (value) => `${value.toFixed(0)}`,
  },
  {
    key: 'signal-2',
    title: 'Signal SIM 2',
    shortTitle: 'SIM 2 signal',
    unit: 'dBm',
    min: -120,
    max: -40,
    colorByNetwork: true,
    emptyMessage: 'Not reported yet — the phone sends one SIM today.',
    value: (reading) => reading.sim2SignalDbm,
    valid: (value) => value < 0,
    format: (value) => `${value.toFixed(0)}`,
  },
  {
    key: 'latency',
    title: 'Server–phone latency',
    shortTitle: 'Latency',
    unit: 'ms',
    value: (reading) => reading.serverPhoneLatencyMs,
    valid: (value) => value > 0,
    format: (value) => `${value.toFixed(0)} ms`,
  },
]

const {
  devices,
  deviceId,
  deviceName,
  loading: loadingDevices,
  load: loadDevice,
  setDevice,
} = useSelectedDevice()

const metrics = ref<DeviceMetrics | null>(null)
const loading = ref(false)
const errorMessage = ref<string | null>(null)
const lastLoadedAt = ref<Date | null>(null)

let refreshTimer: ReturnType<typeof setInterval> | null = null

const todayKey = computed(() => tehranTodayKey())
const yesterdayKey = computed(() => tehranYesterdayKey())
const todayLabel = computed(() => `Today · ${formatTehranDayLabel(todayKey.value)}`)
const yesterdayLabel = computed(() => `Yesterday · ${formatTehranDayLabel(yesterdayKey.value)}`)

const currentStats = computed(() => {
  const reading = metrics.value?.current
  if (!reading) {
    return []
  }
  const asReading: MetricReading = {
    timestamp: reading.recordedAt,
    batteryPercent: reading.batteryPercent,
    batteryTemperatureCelsius: reading.batteryTemperatureCelsius,
    noiseDb: reading.noiseDb,
    jolt: reading.jolt,
    signalStrength: reading.signalStrength,
    sim1SignalDbm: reading.sim1SignalDbm,
    sim2SignalDbm: reading.sim2SignalDbm,
    networkType: reading.networkType,
    serverPhoneLatencyMs: reading.serverPhoneLatencyMs,
  }
  return METRICS.map((definition) => {
    const raw = definition.value(asReading)
    const valid = definition.valid(raw)
    return {
      key: definition.key,
      title: definition.shortTitle ?? definition.title,
      value: valid ? (definition.format ? definition.format(raw) : raw.toFixed(1)) : '—',
    }
  })
})

function splitPoints(definition: MetricDefinition): { today: ChartPoint[]; yesterday: ChartPoint[] } {
  const reading = metrics.value
  if (!reading) {
    return { today: [], yesterday: [] }
  }

  const today: ChartPoint[] = []
  const yesterday: ChartPoint[] = []
  for (const item of reading.history) {
    const value = definition.value(item)
    if (!definition.valid(value)) {
      continue
    }
    const point: ChartPoint = {
      hour: tehranHourOfDay(item.timestamp),
      value,
      networkType: item.networkType,
    }
    const key = tehranDateKey(item.timestamp)
    if (key === todayKey.value) {
      today.push(point)
    } else if (key === yesterdayKey.value) {
      yesterday.push(point)
    }
  }

  today.sort((a, b) => a.hour - b.hour)
  yesterday.sort((a, b) => a.hour - b.hour)
  return { today, yesterday }
}

const chartData = computed(() =>
  METRICS.map((definition) => ({
    definition,
    ...splitPoints(definition),
  })),
)

const hasAnyData = computed(() => chartData.value.some((chart) => chart.today.length > 0))

async function loadMetrics(): Promise<void> {
  if (!deviceId.value) {
    metrics.value = null
    return
  }

  loading.value = true
  errorMessage.value = null
  try {
    metrics.value = await fetchDeviceMetrics(deviceId.value, 'today_yesterday', BUCKET_SECONDS)
    lastLoadedAt.value = new Date()
  } catch (error) {
    // A stale Settings default (e.g. a diag/test device with no readings) must
    // not blank this page: fall back to the most recently active device that
    // does have metrics, and make it the selected device.
    if (isApiError(error) && error.status === 404) {
      const candidates = devices.value
        .filter((device) => device.id !== deviceId.value)
        .sort((a, b) => (b.lastUpdate ?? '').localeCompare(a.lastUpdate ?? ''))
      for (const candidate of candidates) {
        try {
          metrics.value = await fetchDeviceMetrics(candidate.id, 'today_yesterday', BUCKET_SECONDS)
          lastLoadedAt.value = new Date()
          void setDevice(candidate.id)
          return
        } catch {
          // No metrics for this device either — try the next one.
        }
      }
    }
    metrics.value = null
    errorMessage.value = getErrorMessage(error, 'Unable to load device metrics.')
  } finally {
    loading.value = false
  }
}

watch(deviceId, () => {
  void loadMetrics()
})

onMounted(async () => {
  await loadDevice()
  await loadMetrics()
  refreshTimer = setInterval(() => {
    void loadMetrics()
  }, REFRESH_MS)
})

onUnmounted(() => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
})
</script>

<template>
  <AppLayout
    title="Metrics"
    kicker="operations / 04"
    subtitle="Battery, motion, cabin and network readings for today and yesterday."
  >
    <template #actions>
      <span class="pill">
        <span class="dot dot--accent" aria-hidden="true" />
        {{ loadingDevices ? 'Loading…' : deviceName || 'No device' }}
      </span>
      <button
        type="button"
        class="btn btn--ghost cursor-pointer"
        :disabled="loading || !deviceId"
        @click="loadMetrics"
      >
        <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M20 11a8 8 0 1 0-.7 4.3M20 5v6h-6" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        {{ loading ? 'Refreshing…' : 'Refresh' }}
      </button>
    </template>

    <div class="page-stack">
      <ErrorAlert v-if="errorMessage" title="Metrics unavailable" :message="errorMessage" />

      <div v-if="!deviceId && !loadingDevices" class="empty">
        <span class="empty__mark" aria-hidden="true">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
            <path d="M4 19V5M4 19h16M8 17V11M12 17V7M16 17v-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </svg>
        </span>
        <p>Select a device in Settings to see its metrics.</p>
      </div>

      <div v-else-if="loading && !metrics" class="loading-line">
        <span class="dot dot--accent" aria-hidden="true" />
        Loading metrics…
      </div>

      <template v-else-if="metrics">
        <section class="panel panel--flush">
          <div class="panel-head">
            <div class="panel-head__main">
              <span class="dot dot--live" aria-hidden="true" />
              <span class="panel-label">Current readings</span>
              <span class="pill">{{ metrics.current.networkType || 'NET' }}</span>
            </div>
            <span class="panel-meta">Logged {{ formatTehranDateTime(metrics.current.recordedAt) }}</span>
          </div>
          <div class="current-grid">
            <div v-for="stat in currentStats" :key="stat.key" class="stat">
              <p class="stat__label">{{ stat.title }}</p>
              <p class="stat__value">{{ stat.value }}</p>
            </div>
          </div>
        </section>

        <section>
          <div class="section-label mb-2.5">
            Today vs yesterday
            <span v-if="lastLoadedAt" class="faint normal-case tracking-normal">
              · refreshed {{ formatTehranDateTime(lastLoadedAt) }}
            </span>
          </div>

          <div v-if="!hasAnyData" class="empty">
            <p>No readings for today or yesterday yet.</p>
          </div>

          <div v-else class="metric-grid">
            <MetricChart
              v-for="chart in chartData"
              :key="chart.definition.key"
              :title="chart.definition.title"
              :unit="chart.definition.unit"
              :today="chart.today"
              :yesterday="chart.yesterday"
              :today-label="todayLabel"
              :yesterday-label="yesterdayLabel"
              :min="chart.definition.min"
              :max="chart.definition.max"
              :color-by-network="chart.definition.colorByNetwork"
              :empty-message="chart.definition.emptyMessage"
              :format-value="chart.definition.format"
            />
          </div>
        </section>
      </template>
    </div>
  </AppLayout>
</template>

<style scoped>
.current-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(8.5rem, 1fr));
  gap: 0.4rem;
  padding: 0.6rem;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(21rem, 1fr));
  gap: 0.75rem;
}
</style>
