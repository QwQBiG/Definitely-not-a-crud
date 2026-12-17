<script setup>
// 品牌标识组件：左侧是用内联 SVG 画出的金色汽车徽标，右侧是品牌中英文名称。
// 登录页和后台侧栏共用它；唯一属性 compact 为 true 时只保留徽标，用于侧栏收起后的窄状态。
defineProps({
  compact: { type: Boolean, default: false }
})
</script>

<template>
  <!-- 整体容器：compact 为真时挂上同名类名，触发下面缩小徽标的样式。 -->
  <div class="brand-mark" :class="{ compact }">
    <!-- 图形徽标：aria-hidden="true" 表示这是纯装饰图形，读屏软件会跳过它。 -->
    <div class="brand-emblem" aria-hidden="true">
      <!-- viewBox 0 0 64 64 定义 64×64 的绘图坐标系，fill="none" 让形状默认不填充，由各元素自行指定。 -->
      <svg viewBox="0 0 64 64" fill="none">
        <defs>
          <!-- 渐变色定义：bm-gold 从左上到右下由浅金过渡到深铜，供车身描边、车顶和车轮圆环引用。 -->
          <linearGradient id="bm-gold" x1="8" y1="8" x2="56" y2="56" gradientUnits="userSpaceOnUse">
            <stop offset="0" stop-color="#fff0c4" />
            <stop offset="0.48" stop-color="#e8bf75" />
            <stop offset="1" stop-color="#a96b2f" />
          </linearGradient>
        </defs>
        <!-- 底板：深蓝黑色圆角方块，外加一圈半透明的金色细描边。 -->
        <rect x="1.5" y="1.5" width="61" height="61" rx="18" fill="#0b1526" stroke="rgba(232,192,120,.35)" />
        <!-- 车身外轮廓：只描边不填充，描边使用上面的金色渐变。 -->
        <path d="M12 41.5c5.8-13.4 16.3-20.1 32.8-19.2l7.2 9.1-4.4 10.1H20.8z" stroke="url(#bm-gold)" stroke-width="2.6" stroke-linejoin="round" />
        <!-- 车顶：用金色渐变填充的小四边形。 -->
        <path d="M22.8 31.4 30.4 25h11.1l6.4 7.1-3.6 6.3H27.8z" fill="url(#bm-gold)" opacity=".92" />
        <!-- 前后两个车轮：深色填充配金色圆环描边。 -->
        <circle cx="26.3" cy="43.4" r="4.2" fill="#0b1526" stroke="url(#bm-gold)" stroke-width="2.4" />
        <circle cx="44.8" cy="43.4" r="4.2" fill="#0b1526" stroke="url(#bm-gold)" stroke-width="2.4" />
        <!-- 车身左上方的两条速度线，作为装饰细节。 -->
        <path d="M10 22.5h8M7.5 27h6" stroke="#e8c078" stroke-width="1.8" stroke-linecap="round" opacity=".7" />
      </svg>
    </div>
    <!-- 品牌文字：只有非紧凑模式才渲染；v-if 为假时这一整块 DOM 都不存在。 -->
    <div v-if="!compact" class="brand-words">
      <strong>以太汽车</strong>
      <span>ETHER AUTO · SALES INTELLIGENCE</span>
    </div>
  </div>
</template>

<style scoped>
/* 根容器：以行内弹性盒横向排列徽标与文字，垂直居中；gap 是两者间距，文字颜色为暖白色。 */
.brand-mark {
  display: inline-flex;
  align-items: center;
  gap: 13px;
  color: #f8f5ef;
}
/* 徽标尺寸：固定 46px 见方，flex: none 禁止它在窄容器里被压缩，投影让徽标轻微浮起。 */
.brand-emblem {
  width: 46px;
  height: 46px;
  flex: none;
  filter: drop-shadow(0 8px 16px rgba(0, 0, 0, 0.35));
}
/* SVG 撑满徽标容器并改成块级元素，去掉行内元素基线留下的底部空隙。 */
.brand-emblem svg {
  width: 100%;
  height: 100%;
  display: block;
}
/* 文字区：中文名与英文副标题上下排列，行高压到 1，white-space: nowrap 防止窄容器中折成两行。 */
.brand-words {
  display: flex;
  flex-direction: column;
  gap: 3px;
  line-height: 1;
  white-space: nowrap;
}
/* 中文品牌名：展示字体、22px、加粗并拉开字距，作为视觉主标题。 */
.brand-words strong {
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.12em;
}
/* 英文副标题：字号很小、字距很宽，颜色使用半透明的品牌金色做辅助点缀。 */
.brand-words span {
  font-family: var(--font-display);
  font-size: 8.5px;
  letter-spacing: 0.2em;
  color: rgba(232, 192, 120, 0.84);
}
/* 紧凑模式：只显示徽标时把它从 46px 缩到 40px，适配收窄后的侧栏高度与间距。 */
.compact .brand-emblem {
  width: 40px;
  height: 40px;
}
</style>
