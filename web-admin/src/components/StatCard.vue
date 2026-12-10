<script setup>
defineProps({
  label: String,
  value: [String, Number],
  delta: String,
  tone: { type: String, default: 'muted' },
  clickable: { type: Boolean, default: false },
});
defineEmits(['click']);
</script>

<template>
  <button
    v-if="clickable"
    type="button"
    class="stat stat--clickable card"
    @click="$emit('click')"
  >
    <span class="stat__label muted">{{ label }}</span>
    <span class="stat__value display">{{ value }}</span>
    <span class="stat__delta" :class="`stat__delta--${tone}`">{{ delta }}</span>
  </button>
  <div v-else class="stat card">
    <span class="stat__label muted">{{ label }}</span>
    <span class="stat__value display">{{ value }}</span>
    <span class="stat__delta" :class="`stat__delta--${tone}`">{{ delta }}</span>
  </div>
</template>

<style scoped>
.stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.stat--clickable {
  width: 100%;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, transform 0.15s ease;
}
.stat--clickable:hover {
  border-color: #b30000;
  transform: translateY(-2px);
}
.stat__label {
  font-size: 13px;
}
.stat__value {
  font-size: 40px;
  line-height: 1;
}
.stat__delta {
  font-size: 12px;
  font-weight: 600;
}
.stat__delta--warning {
  color: var(--warning);
}
.stat__delta--info {
  color: var(--info);
}
.stat__delta--danger {
  color: var(--danger);
}
.stat__delta--success {
  color: var(--success);
}
</style>
