<script setup lang="ts">
import { onMounted, ref } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import { fetchLoginLogs } from '@/services/api/logs'
import { getErrorMessage } from '@/services/api/errors'
import { formatTehranDateTime } from '@/utils/tehranTime'
import type { LoginLogEntry } from '@/types/api'

const loginLogs = ref<LoginLogEntry[]>([])
const loading = ref(true)
const errorMessage = ref<string | null>(null)

function formatTimestamp(value: string | undefined): string {
  return formatTehranDateTime(value)
}

function shortenUserAgent(value: string): string {
  const trimmed = value.trim()
  if (trimmed.length <= 96) {
    return trimmed || '--'
  }
  return `${trimmed.slice(0, 93)}…`
}

async function loadLogs(): Promise<void> {
  loading.value = true
  errorMessage.value = null

  try {
    loginLogs.value = await fetchLoginLogs(80)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to load logs.')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadLogs()
})
</script>

<template>
  <AppLayout
    title="Logs"
    kicker="operations / 05"
    subtitle="Sign-in audit history."
  >
    <template #actions>
      <span class="pill">{{ loginLogs.length }} auth</span>
      <button type="button" class="btn btn--ghost cursor-pointer" :disabled="loading" @click="loadLogs">
        <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M20 11a8 8 0 1 0-.7 4.3M20 5v6h-6" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
        {{ loading ? 'Loading…' : 'Refresh' }}
      </button>
    </template>

    <div class="page-stack">
      <ErrorAlert v-if="errorMessage" title="Logs unavailable" :message="errorMessage" />

      <div v-if="loading" class="loading-line">
        <span class="dot dot--accent" aria-hidden="true" />
        Loading logs…
      </div>

      <template v-else>
        <section class="panel panel--flush">
          <div class="panel-head">
            <div class="panel-head__main">
              <span class="panel-label">Sign-in attempts</span>
            </div>
            <span class="panel-meta">Recent web and admin logins</span>
          </div>

          <div v-if="loginLogs.length === 0" class="p-8 text-center text-sm text-[var(--muted)]">
            No sign-in attempts recorded yet.
          </div>

          <div v-else class="overflow-x-auto">
            <table class="data-table">
              <thead>
                <tr>
                  <th>When</th>
                  <th>User</th>
                  <th>IP</th>
                  <th>Result</th>
                  <th class="hidden lg:table-cell">Client</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="entry in loginLogs" :key="entry.id">
                  <td class="cell-mono cell-nowrap">{{ formatTimestamp(entry.attemptedAt) }}</td>
                  <td>{{ entry.username }}</td>
                  <td class="cell-mono">{{ entry.ip }}</td>
                  <td>
                    <span class="pill" :class="entry.success ? 'pill--live' : 'pill--danger'">
                      <span class="dot" :class="entry.success ? 'dot--live' : 'dot--danger'" aria-hidden="true" />
                      {{ entry.success ? 'OK' : 'Failed' }}
                    </span>
                  </td>
                  <td class="hidden max-w-md truncate text-xs text-[var(--faint)] lg:table-cell">
                    {{ shortenUserAgent(entry.browserInfo) }}
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      </template>
    </div>
  </AppLayout>
</template>
