<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import { fetchDevices } from '@/services/api/devices'
import { fetchSettings, updateSettings } from '@/services/api/settings'
import { getErrorMessage } from '@/services/api/errors'
import type { AppSettings, Device } from '@/types/api'

const devices = ref<Device[]>([])
const loading = ref(true)
const saving = ref(false)
const errorMessage = ref<string | null>(null)
const successMessage = ref<string | null>(null)

const form = reactive<AppSettings>({
  notificationsEnabled: true,
  temperatureUnit: 'celsius',
  noiseAlertThresholdDb: 70,
  defaultDeviceId: undefined,
})

async function loadPageData(): Promise<void> {
  loading.value = true
  errorMessage.value = null
  successMessage.value = null

  try {
    const [settings, deviceList] = await Promise.all([fetchSettings(), fetchDevices()])
    Object.assign(form, settings)
    devices.value = deviceList
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to load settings.')
  } finally {
    loading.value = false
  }
}

async function handleSave(): Promise<void> {
  saving.value = true
  errorMessage.value = null
  successMessage.value = null

  try {
    const updated = await updateSettings({ ...form })
    Object.assign(form, updated)
    successMessage.value = 'Settings saved successfully.'
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to save settings.')
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  void loadPageData()
})
</script>

<template>
  <AppLayout
    title="Settings"
    kicker="operations / 06"
    subtitle="Device selection, display and alerts."
  >
    <template #actions>
      <button
        type="button"
        class="btn btn--primary cursor-pointer"
        :disabled="saving || loading"
        @click="handleSave"
      >
        <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2Z" stroke="currentColor" stroke-width="1.7" />
          <path d="M17 21v-8H7v8" stroke="currentColor" stroke-width="1.7" />
          <path d="M7 3v5h8" stroke="currentColor" stroke-width="1.7" />
        </svg>
        {{ saving ? 'Saving…' : 'Save settings' }}
      </button>
    </template>

    <div class="page-stack">
      <ErrorAlert v-if="errorMessage" title="Settings error" :message="errorMessage" />
      <div v-if="successMessage" class="alert alert--success" role="status">
        <span class="dot dot--live mt-1.5" aria-hidden="true" />
        <p>{{ successMessage }}</p>
      </div>

      <div v-if="loading" class="loading-line">
        <span class="dot dot--accent" aria-hidden="true" />
        Loading settings…
      </div>

      <div v-else class="settings-layout">
        <form class="page-stack" @submit.prevent="handleSave">
          <section id="device">
            <div class="section-label mb-2">01 / Device</div>
            <div class="panel panel--flush">
              <div class="settings-row settings-row--stacked">
                <div>
                  <p class="settings-row__label">Selected device</p>
                  <p class="settings-row__help">
                    Used by Device, Gallery and Metrics. Picking a row on Device changes it too.
                  </p>
                </div>
                <div class="settings-row__control">
                  <select v-model="form.defaultDeviceId" class="select">
                    <option :value="undefined">Automatic — first online device</option>
                    <option v-for="device in devices" :key="device.id" :value="device.id">
                      {{ device.name || device.id }}{{ device.status ? ` · ${device.status}` : '' }}
                    </option>
                  </select>
                </div>
              </div>
            </div>
          </section>

          <section id="display">
            <div class="section-label mb-2">02 / Display</div>
            <div class="panel panel--flush">
              <div class="settings-row">
                <div>
                  <p class="settings-row__label">Temperature unit</p>
                  <p class="settings-row__help">Celsius or Fahrenheit in readings and charts.</p>
                </div>
                <div class="settings-row__control">
                  <select v-model="form.temperatureUnit" class="select">
                    <option value="celsius">Celsius</option>
                    <option value="fahrenheit">Fahrenheit</option>
                  </select>
                </div>
              </div>
            </div>
          </section>

          <section id="alerts">
            <div class="section-label mb-2">03 / Alerts</div>
            <div class="panel panel--flush">
              <div class="settings-row">
                <div>
                  <p class="settings-row__label">Enable alerts</p>
                  <p class="settings-row__help">Receive alerts when noise crosses your threshold.</p>
                </div>
                <div class="settings-row__control">
                  <input
                    v-model="form.notificationsEnabled"
                    type="checkbox"
                    class="switch"
                    aria-label="Enable notifications"
                  />
                </div>
              </div>

              <div class="settings-row">
                <div>
                  <p class="settings-row__label">Noise alert threshold</p>
                  <p class="settings-row__help">Trigger notifications above this cabin level (dB).</p>
                </div>
                <div class="settings-row__control">
                  <input
                    v-model.number="form.noiseAlertThresholdDb"
                    type="number"
                    min="0"
                    max="140"
                    step="1"
                    class="input"
                  />
                </div>
              </div>
            </div>
          </section>

          <div class="settings-save">
            <p class="mr-auto font-mono text-[0.5625rem] uppercase tracking-[0.12em] text-[var(--faint)]">
              Settings sync to the API
            </p>
            <button type="submit" class="btn btn--primary cursor-pointer" :disabled="saving">
              {{ saving ? 'Saving…' : 'Save settings' }}
            </button>
          </div>
        </form>

        <aside class="panel settings-index" aria-label="Settings sections">
          <p class="section-label mb-2">On this page</p>
          <a href="#device"><span>01</span> Device</a>
          <a href="#display"><span>02</span> Display</a>
          <a href="#alerts"><span>03</span> Alerts</a>
          <p class="mt-3 border-t border-[var(--border)] pt-3 text-[0.6875rem] leading-relaxed text-[var(--faint)]">
            The phone sends telemetry and images only when the server requests them (Device → Capture now). Copilot settings stay on the device.
          </p>
        </aside>
      </div>
    </div>
  </AppLayout>
</template>
