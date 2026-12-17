<script setup>
defineProps({
  compact: { type: Boolean, default: false }
})
</script>

<template>
  <div class="brand-mark" :class="{ compact }">
    <div class="brand-emblem" aria-hidden="true">
      <svg viewBox="0 0 64 64" fill="none">
        <defs>
          <linearGradient id="bm-gold" x1="8" y1="8" x2="56" y2="56" gradientUnits="userSpaceOnUse">
            <stop offset="0" stop-color="#fff0c4" />
            <stop offset="0.48" stop-color="#e8bf75" />
            <stop offset="1" stop-color="#a96b2f" />
          </linearGradient>
        </defs>
        <rect x="1.5" y="1.5" width="61" height="61" rx="18" fill="#0b1526" stroke="rgba(232,192,120,.35)" />
        <path d="M12 41.5c5.8-13.4 16.3-20.1 32.8-19.2l7.2 9.1-4.4 10.1H20.8z" stroke="url(#bm-gold)" stroke-width="2.6" stroke-linejoin="round" />
        <path d="M22.8 31.4 30.4 25h11.1l6.4 7.1-3.6 6.3H27.8z" fill="url(#bm-gold)" opacity=".92" />
        <circle cx="26.3" cy="43.4" r="4.2" fill="#0b1526" stroke="url(#bm-gold)" stroke-width="2.4" />
        <circle cx="44.8" cy="43.4" r="4.2" fill="#0b1526" stroke="url(#bm-gold)" stroke-width="2.4" />
        <path d="M10 22.5h8M7.5 27h6" stroke="#e8c078" stroke-width="1.8" stroke-linecap="round" opacity=".7" />
      </svg>
    </div>
    <div v-if="!compact" class="brand-words">
      <strong>以太汽车</strong>
      <span>ETHER AUTO · SALES INTELLIGENCE</span>
    </div>
  </div>
</template>

<style scoped>
.brand-mark {
  display: inline-flex;
  align-items: center;
  gap: 13px;
  color: #f8f5ef;
}
.brand-emblem {
  width: 46px;
  height: 46px;
  flex: none;
  filter: drop-shadow(0 8px 16px rgba(0, 0, 0, 0.35));
}
.brand-emblem svg {
  width: 100%;
  height: 100%;
  display: block;
}
.brand-words {
  display: flex;
  flex-direction: column;
  gap: 3px;
  line-height: 1;
  white-space: nowrap;
}
.brand-words strong {
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.12em;
}
.brand-words span {
  font-family: var(--font-display);
  font-size: 8.5px;
  letter-spacing: 0.2em;
  color: rgba(232, 192, 120, 0.84);
}
.compact .brand-emblem {
  width: 40px;
  height: 40px;
}
</style>

