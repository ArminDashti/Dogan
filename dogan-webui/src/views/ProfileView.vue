<script setup lang="ts">
import { computed } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import { useAuthStore } from '@/stores/auth'
import { formatUserDisplayName, userInitials } from '@/utils/userDisplay'

const authStore = useAuthStore()

const displayName = computed(() => formatUserDisplayName(authStore.user))
const initials = computed(() => userInitials(authStore.user))
</script>

<template>
  <AppLayout
    title="Profile"
    kicker="account / operator"
    subtitle="Your account and workspace identity."
  >
    <div class="page-stack max-w-[52rem]">
      <section>
        <div class="section-label mb-2">Account</div>
        <div class="panel panel--flush">
          <div class="flex items-center gap-4 p-4">
            <span class="rail-avatar !h-14 !w-14 !text-base">{{ initials }}</span>
            <div class="min-w-0 flex-1">
              <p class="truncate text-[1.05rem] font-semibold text-[var(--text)]">{{ displayName }}</p>
              <p class="truncate font-mono text-xs text-[var(--muted)]">{{ authStore.user?.email }}</p>
            </div>
            <span class="pill pill--accent">
              <span class="dot dot--accent" aria-hidden="true" />
              Operator
            </span>
          </div>
          <div class="settings-row">
            <div>
              <p class="settings-row__label">Session</p>
              <p class="settings-row__help">Bearer token stored on this device.</p>
            </div>
            <span class="mono text-[0.625rem] uppercase tracking-[0.1em] text-[var(--live)]">
              Authenticated
            </span>
          </div>
        </div>
      </section>

      <section>
        <div class="section-label mb-2">Workspace</div>
        <div class="panel panel--flush">
          <div class="settings-row">
            <div>
              <p class="settings-row__label">Console</p>
              <p class="settings-row__help">Dogan field operations.</p>
            </div>
            <span class="mono text-[0.6875rem] text-[var(--muted)]">FIELD CONSOLE</span>
          </div>
          <div class="settings-row">
            <div>
              <p class="settings-row__label">Sections</p>
              <p class="settings-row__help">Device, Stream, Gallery, Metrics, Logs, Settings.</p>
            </div>
            <span class="mono text-[0.6875rem] text-[var(--muted)]">06</span>
          </div>
        </div>
      </section>

      <section>
        <div class="section-label mb-2">About</div>
        <div class="panel p-4 text-sm leading-relaxed text-[var(--muted)]">
          <p>
            Dogan monitors edge devices, live streams and telemetry from one control center.
            Camera feeds run over MediaMTX with WebRTC and HLS.
          </p>
          <p class="mt-3">
            <a
              href="https://github.com/armindashti"
              target="_blank"
              rel="noopener noreferrer"
              class="link font-mono text-xs"
            >
              GitHub — armindashti
            </a>
          </p>
        </div>
      </section>
    </div>
  </AppLayout>
</template>
