<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    color?: string;
  }>(),
  {
    color: "var(--ui-primary)",
  },
);

// Deterministic coordinates prevent SSR/CSR hydration mismatch and keep DOM light.
const points = [
  { x: 64, y: 34, r: 1.8, o: 0.7 },
  { x: 148, y: 82, r: 1.2, o: 0.45 },
  { x: 220, y: 26, r: 1.6, o: 0.65 },
  { x: 312, y: 112, r: 1.4, o: 0.5 },
  { x: 388, y: 48, r: 2.0, o: 0.75 },
  { x: 462, y: 144, r: 1.3, o: 0.45 },
  { x: 530, y: 32, r: 1.7, o: 0.65 },
  { x: 615, y: 96, r: 1.5, o: 0.55 },
  { x: 690, y: 24, r: 1.9, o: 0.7 },
  { x: 764, y: 130, r: 1.2, o: 0.45 },
  { x: 838, y: 58, r: 1.6, o: 0.65 },
  { x: 910, y: 118, r: 1.8, o: 0.7 },
  { x: 964, y: 38, r: 1.3, o: 0.5 },
  { x: 184, y: 156, r: 1.5, o: 0.5 },
  { x: 422, y: 102, r: 1.1, o: 0.4 },
  { x: 576, y: 158, r: 1.6, o: 0.6 },
  { x: 728, y: 74, r: 1.3, o: 0.45 },
  { x: 882, y: 154, r: 1.5, o: 0.55 },
];
</script>

<template>
  <div class="absolute pointer-events-none inset-0 overflow-hidden" aria-hidden="true">
    <svg
      class="w-full h-full"
      viewBox="0 0 1017 181"
      preserveAspectRatio="xMidYMid slice"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
    >
      <defs>
        <radialGradient
          id="qsc-stars-glow"
          cx="50%"
          cy="10%"
          r="65%"
          gradientUnits="objectBoundingBox"
        >
          <stop :stop-color="props.color" stop-opacity="0.22" />
          <stop offset="1" :stop-color="props.color" stop-opacity="0" />
        </radialGradient>
      </defs>
      <rect width="1017" height="181" fill="url(#qsc-stars-glow)" />
      <circle
        v-for="(pt, idx) in points"
        :key="idx"
        :cx="pt.x"
        :cy="pt.y"
        :r="pt.r"
        :fill="props.color"
        :fill-opacity="pt.o"
      />
    </svg>
  </div>
</template>
