<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import SidebarUserProfile from '@/components/SidebarUserProfile.vue'
import { useSystemStatus } from '@/composables/useSystemStatus'

const props = defineProps<{
  collapsed?: boolean
  mobileOpen?: boolean
}>()

const emit = defineEmits<{
  toggleCollapse: []
  closeMobile: []
}>()

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const { state, health } = useSystemStatus()

const effectiveCollapsed = computed(() => Boolean(props.collapsed) && !props.mobileOpen)

const navigation = [
  { label: 'Device', to: '/device', icon: 'device' as const, index: '01' },
  { label: 'Stream', to: '/stream', icon: 'stream' as const, index: '02' },
  { label: 'Gallery', to: '/gallery', icon: 'gallery' as const, index: '03' },
  { label: 'Metrics', to: '/metrics', icon: 'metrics' as const, index: '04' },
  { label: 'Logs', to: '/logs', icon: 'logs' as const, index: '05' },
  { label: 'Settings', to: '/settings', icon: 'settings' as const, index: '06' },
]

const activePath = computed(() => route.path)

function isActive(to: string): boolean {
  if (to === '/metrics') {
    return activePath.value.startsWith('/metrics')
  }
  return activePath.value === to || activePath.value.startsWith(`${to}/`)
}

async function handleLogout(): Promise<void> {
  await authStore.logout()
  await router.push({ name: 'login' })
}

const apiLabel = computed(() => {
  if (state.value === 'online') return 'Online'
  if (state.value === 'offline') return 'Offline'
  return 'Syncing'
})

const apiDotClass = computed(() => {
  if (state.value === 'online') return 'dot dot--live'
  if (state.value === 'offline') return 'dot dot--danger'
  return 'dot'
})
</script>

<template>
  <aside
    class="rail"
    :class="{ 'rail--collapsed': effectiveCollapsed, 'is-open': mobileOpen }"
    aria-label="Primary navigation"
  >
    <div class="rail-head">
      <div class="rail-brand">
        <span class="rail-brand__mark" aria-hidden="true">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="7.2" stroke="currentColor" stroke-width="1.6" />
            <circle cx="12" cy="12" r="2.6" stroke="currentColor" stroke-width="1.6" />
            <path
              d="M12 2.2v3M12 18.8v3M2.2 12h3M18.8 12h3"
              stroke="currentColor"
              stroke-width="1.6"
              stroke-linecap="round"
            />
          </svg>
        </span>
        <div class="rail-brand__text min-w-0">
          <p class="rail-brand__wordmark">Dogan</p>
          <p class="rail-brand__sub">Field console</p>
        </div>
      </div>

      <button
        type="button"
        class="rail-collapse btn btn--ghost btn--icon btn--sm"
        :aria-label="effectiveCollapsed ? 'Expand navigation' : 'Collapse navigation'"
        :title="effectiveCollapsed ? 'Expand navigation' : 'Collapse navigation'"
        @click="emit('toggleCollapse')"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path
            :d="effectiveCollapsed ? 'M9 18l6-6-6-6' : 'M15 18l-6-6 6-6'"
            stroke="currentColor"
            stroke-width="1.8"
            stroke-linecap="round"
            stroke-linejoin="round"
          />
        </svg>
      </button>

      <button
        type="button"
        class="rail-close btn btn--ghost btn--icon btn--sm"
        aria-label="Close navigation"
        @click="emit('closeMobile')"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M6 6l12 12M18 6L6 18" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
        </svg>
      </button>
    </div>

    <div class="rail-status" :class="{ 'rail-status--collapsed': effectiveCollapsed }">
      <div class="status-row">
        <span>API</span>
        <span class="status-value">
          <span :class="apiDotClass" aria-hidden="true" />
          {{ apiLabel }}
        </span>
      </div>
      <div class="status-row">
        <span>Stream</span>
        <strong>{{ health?.streamingConfigured ? 'Ready' : 'Unset' }}</strong>
      </div>
      <div class="status-row">
        <span>Turn</span>
        <strong class="truncate">{{ health?.turnDomain || '—' }}</strong>
      </div>
    </div>

    <nav class="rail-nav" aria-label="Sections">
      <p class="rail-section-label">Sections</p>
      <RouterLink
        v-for="item in navigation"
        :key="item.to"
        :to="item.to"
        class="rail-link"
        :class="{ 'is-active': isActive(item.to) }"
        :title="effectiveCollapsed ? item.label : undefined"
      >
        <span class="rail-link__index" aria-hidden="true">{{ item.index }}</span>
        <svg class="rail-link__icon" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <template v-if="item.icon === 'device'">
            <rect x="7" y="2.5" width="10" height="19" rx="2" stroke="currentColor" stroke-width="1.7" />
            <path d="M10 5.5h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            <circle cx="12" cy="18.5" r="1" fill="currentColor" />
          </template>
          <template v-else-if="item.icon === 'stream'">
            <path d="M5 5l12 7-12 7V5Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
          </template>
          <template v-else-if="item.icon === 'gallery'">
            <rect x="3" y="5" width="18" height="14" rx="2" stroke="currentColor" stroke-width="1.7" />
            <circle cx="8.5" cy="10" r="1.5" fill="currentColor" />
            <path d="M21 16l-5-5L8 19" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </template>
          <template v-else-if="item.icon === 'settings'">
            <circle cx="12" cy="12" r="3" stroke="currentColor" stroke-width="1.7" />
            <path
              d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
              stroke="currentColor"
              stroke-width="1.7"
              stroke-linecap="round"
            />
          </template>
          <template v-else-if="item.icon === 'logs'">
            <path
              d="M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2"
              stroke="currentColor"
              stroke-width="1.7"
              stroke-linejoin="round"
            />
            <path d="M9 5a2 2 0 0 1 2-2h2a2 2 0 0 1 2 2a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2Z" stroke="currentColor" stroke-width="1.7" />
            <path d="M9 12h6M9 16h6" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </template>
          <template v-else>
            <path d="M4 19V5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            <path d="M4 19h16" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            <path d="M8 17V11" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            <path d="M12 17V7" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            <path d="M16 17v-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </template>
        </svg>
        <span class="rail-link__label">{{ item.label }}</span>
      </RouterLink>
    </nav>

    <div class="mt-auto">
      <SidebarUserProfile :collapsed="effectiveCollapsed" />
      <div class="rail-signout">
        <button
          type="button"
          class="rail-link w-full cursor-pointer"
          :class="{ 'justify-center': effectiveCollapsed }"
          :disabled="authStore.loading"
          :aria-label="effectiveCollapsed ? 'Sign out' : undefined"
          :title="effectiveCollapsed ? 'Sign out' : undefined"
          @click="handleLogout"
        >
          <svg class="rail-link__icon" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            <path d="M16 17l5-5-5-5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M21 12H9" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </svg>
          <span class="rail-link__label">{{ authStore.loading ? 'Signing out…' : 'Sign out' }}</span>
        </button>
      </div>
    </div>
  </aside>
</template>

<style scoped>
.rail-head {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.85rem 0.7rem;
  border-bottom: 1px solid var(--border);
}

.rail-collapse {
  margin-left: auto;
}

.rail-close {
  display: none;
  margin-left: auto;
}

.rail-status {
  margin: 0.75rem 0.7rem 0.25rem;
  padding: 0.55rem 0.65rem;
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface-inset);
}

.rail-status--collapsed {
  padding: 0.45rem;
  align-items: center;
}

.rail-status--collapsed .status-row {
  display: none;
}

.rail-status--collapsed::after {
  content: '';
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: var(--accent);
}

.status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  font-family: var(--font-mono);
  font-size: 0.5625rem;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--faint);
}

.status-row strong {
  font-weight: 500;
  color: var(--muted);
  max-width: 7rem;
}

.status-value {
  display: inline-flex;
  align-items: center;
  gap: 0.32rem;
  color: var(--muted);
}

.rail-nav {
  flex: 1;
  padding: 0.5rem 0.7rem;
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
  overflow-y: auto;
}

.rail--collapsed .rail-status .status-row {
  display: none;
}

.rail-signout {
  padding: 0 0.7rem 0.2rem;
}

@media (max-width: 900px) {
  .rail-collapse {
    display: none;
  }

  .rail-close {
    display: inline-flex;
  }
}
</style>
