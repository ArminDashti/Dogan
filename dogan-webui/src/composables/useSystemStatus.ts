import { onMounted, onUnmounted, ref } from 'vue'
import { fetchHealth } from '@/services/api/health'
import type { HealthStatus } from '@/types/api'

export type SystemState = 'unknown' | 'online' | 'offline'

const state = ref<SystemState>('unknown')
const health = ref<HealthStatus | null>(null)
const checkedAt = ref<Date | null>(null)

let timer: ReturnType<typeof setInterval> | null = null
let subscribers = 0

async function probe(): Promise<void> {
  try {
    health.value = await fetchHealth()
    state.value = 'online'
  } catch {
    health.value = null
    state.value = 'offline'
  } finally {
    checkedAt.value = new Date()
  }
}

export function useSystemStatus() {
  onMounted(() => {
    subscribers += 1
    void probe()
    if (!timer) {
      timer = setInterval(() => {
        void probe()
      }, 30_000)
    }
  })

  onUnmounted(() => {
    subscribers -= 1
    if (subscribers <= 0 && timer) {
      clearInterval(timer)
      timer = null
    }
  })

  return { state, health, checkedAt }
}
