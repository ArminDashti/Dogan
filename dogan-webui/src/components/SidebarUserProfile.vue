<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { formatUserDisplayName, userInitials } from '@/utils/userDisplay'

defineProps<{
  collapsed?: boolean
}>()

const authStore = useAuthStore()

const displayName = computed(() => formatUserDisplayName(authStore.user))
const initials = computed(() => userInitials(authStore.user))
</script>

<template>
  <div v-if="authStore.user" class="rail-user-wrap">
    <div class="rail-user" :class="{ 'justify-center': collapsed }">
      <RouterLink
        to="/profile"
        class="rail-avatar"
        :title="displayName"
        :aria-label="`Profile: ${displayName}`"
      >
        {{ initials }}
      </RouterLink>
      <RouterLink
        v-if="!collapsed"
        to="/profile"
        class="rail-user__text min-w-0 flex-1 no-underline"
        :title="displayName"
      >
        <span class="block truncate text-[0.8125rem] font-medium text-[var(--text)]">{{ displayName }}</span>
        <span class="block truncate font-mono text-[0.5625rem] tracking-[0.06em] text-[var(--faint)]">
          {{ authStore.user.email }}
        </span>
      </RouterLink>
      <RouterLink
        v-if="!collapsed"
        to="/settings"
        class="rail-gear"
        aria-label="Settings"
        title="Settings"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <circle cx="12" cy="12" r="3" stroke="currentColor" stroke-width="1.7" />
          <path
            d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
            stroke="currentColor"
            stroke-width="1.7"
            stroke-linecap="round"
          />
        </svg>
      </RouterLink>
    </div>
  </div>
</template>

<style scoped>
.rail-user-wrap {
  border-top: 1px solid var(--border);
}

.rail-user__text {
  text-decoration: none;
}

.rail-gear {
  display: grid;
  place-items: center;
  width: 1.9rem;
  height: 1.9rem;
  flex-shrink: 0;
  border-radius: var(--radius-sm);
  color: var(--faint);
  transition:
    color 0.16s ease,
    background 0.16s ease;
}

.rail-gear:hover {
  color: var(--accent);
  background: var(--accent-soft);
}
</style>
