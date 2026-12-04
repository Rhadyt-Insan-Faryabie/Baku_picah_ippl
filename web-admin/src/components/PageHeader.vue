<script setup>
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  icon: { type: String, default: 'fa-solid fa-layer-group' },
});
</script>

<template>
  <div class="bp-page-header flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-4">
    <div class="flex items-center gap-3">
      <div class="bp-page-header__icon flex items-center justify-center w-10 h-10 rounded-lg">
        <i :class="icon"></i>
      </div>
      <div>
        <h2 class="text-lg font-bold tracking-wide text-neutral-100 m-0">{{ title }}</h2>
        <p v-if="subtitle" class="text-xs text-neutral-400 m-0 mt-0.5">{{ subtitle }}</p>
      </div>
    </div>
    <div class="flex items-center gap-2">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.bp-page-header__icon {
  background: var(--blood-soft);
  border: 1px solid rgba(179, 0, 0, 0.35);
  color: #ff6b6b;
}
</style>
