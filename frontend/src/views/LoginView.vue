<script setup>
// 登录页面：左侧是品牌宣传与汽车插画，右侧是登录表单与演示账号快速填入入口。
// 登录成功后保存状态，并把用户送回登录前想访问的页面（或默认进入驾驶舱）。
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

// router 用于编程式跳转（登录成功后 replace 到目标页）；route 用于读取地址栏查询参数；auth 是登录状态仓库。
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

// 登录表单数据（响应式对象）：用户名初始预填为 admin，口令输入框初始为空。
// 两个原生 input 通过 v-model 分别绑定这里的 username 与 password 字段。
const form = reactive({ username: 'admin', password: '' })
// 是否正在提交登录请求：true 时提交按钮禁用并显示旋转图标与“正在验证身份…”文字，submit 开头也用它阻止重复提交。
const loading = ref(false)
// 登录失败时显示在表单里的错误说明；有值时错误条才渲染，开始新提交或填入演示信息时清空。
const errorText = ref('')
// 是否让登录卡片播放左右抖动动画：fail() 时设为 true 触发，520ms 后复位，使下一次失败可以重新播放。
const shake = ref(false)

// 背景星点的静态参数，共 22 个。每一项包含 left / top 百分比位置、delay 闪烁延迟、duration 周期、size 圆点直径。
// 用索引 index 做取模和算术组合生成固定“伪随机”结果，保证渲染可复现；它们只用于模板里的内联样式，不参与业务逻辑。
const particles = Array.from({ length: 22 }, (_, index) => ({
  left: `${(index * 37 + 11) % 100}%`,
  top: `${(index * 23 + 7) % 88}%`,
  delay: `${(index % 9) * 0.7}s`,
  duration: `${4 + (index % 6)}s`,
  size: `${1 + (index % 3)}px`
}))

// 快速填入演示登录信息：入参 type 为 'admin' 或 'sales'，分别把对应角色的一套演示用户名与口令写入表单，
// 同时清空错误文字并用成功消息提示；只填充不提交，用户仍需点击“进入数据中枢”。
function fillAccount(type) {
  if (type === 'admin') {
    form.username = 'admin'
    form.password = 'Admin@123456'
  } else {
    form.username = 'sales'
    form.password = 'Sales@123456'
  }
  errorText.value = ''
  ElMessage.success(type === 'admin' ? '已填入管理员演示账号，点击进入系统' : '已填入销售员演示账号，点击进入系统')
}

// 处理登录表单提交（模板 form 的 submit 事件已 .prevent 阻止页面刷新）：
// 1) 正在加载则直接返回，避免重复请求；
// 2) 清空旧错误，检查用户名去空格后与口令都不能为空，否则调用 fail 提示并结束；
// 3) 打开 loading，调用 auth.login() 提交并等待返回的用户对象；仓库内部会同时保存令牌与用户信息；
// 4) 成功后提示欢迎语，读取地址栏的 redirect 查询参数：仅当它是字符串时作为回跳目标，否则回到驾驶舱；
//    用 router.replace 替换当前历史记录，登录后按后退不会回到登录页；
// 5) 失败时把后端或网络错误交给 fail 显示；finally 无论结果都关闭 loading。
async function submit() {
  if (loading.value) return
  errorText.value = ''
  if (!form.username.trim() || !form.password) {
    fail('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const user = await auth.login({ username: form.username.trim(), password: form.password })
    ElMessage.success(`欢迎回来，${user.displayName}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
    router.replace(redirect)
  } catch (error) {
    fail(error.message || '登录失败，请稍后再试')
  } finally {
    loading.value = false
  }
}

// 统一展示登录错误：入参 message 是提示文字；写入 errorText 显示错误条，并把 shake 置为 true 播放抖动，
// 520 毫秒后通过定时器把 shake 复位为 false，这样下一次出错时动画能再次触发。
function fail(message) {
  errorText.value = message
  shake.value = true
  window.setTimeout(() => { shake.value = false }, 520)
}
</script>

<template>
  <!-- 登录页根容器：全屏深蓝夜色场景，内部依次叠放装饰背景、页头品牌、左右分栏的主体和页脚。 -->
  <div class="login-scene">
    <!-- 背景：极光、网格与道路流光全部由 CSS / SVG 绘制，不依赖外部图片 -->
    <div class="aurora aurora-a"></div>
    <div class="aurora aurora-b"></div>
    <div class="aurora aurora-c"></div>
    <!-- 网格与星点：noise-grid 是用 CSS 渐变绘制的透视网格；stars 内的 i 遍历 particles，
         用内联样式绑定每颗星的位置、大小、闪烁延迟与周期，纯装饰且不接收鼠标事件。 -->
    <div class="noise-grid"></div>
    <div class="stars">
      <i
        v-for="(p, index) in particles"
        :key="index"
        :style="{ left: p.left, top: p.top, width: p.size, height: p.size, animationDelay: p.delay, animationDuration: p.duration }"
      ></i>
    </div>
    <div class="speed-line line-1"></div>
    <div class="speed-line line-2"></div>
    <div class="speed-line line-3"></div>

    <!-- 页头：左侧 BrandMark 品牌标识，右侧是带脉冲绿点的平台英文胶囊。 -->
    <header class="login-header">
      <BrandMark />
      <div class="header-pill">
        <span class="pulse-dot"></span>
        SALES INTELLIGENCE PLATFORM
      </div>
    </header>

    <!-- 主体两栏：左侧 hero-panel 负责品牌宣传与汽车插画，右侧 login-panel 放置登录卡片。 -->
    <main class="login-main">
      <section class="hero-panel">
        <!-- 宣传文案区：英文眉题、两行主标题、两行说明文字，以及下方三组静态指标（05 品牌矩阵 / 04 区域市场 / 04 季度全景）。 -->
        <div class="hero-kicker">
          <span class="k-line"></span>
          <span>FORWARD THINKING · DATA DRIVEN</span>
        </div>
        <h1>
          <span class="hero-thin">驭见每一程</span>
          <span class="hero-bold">洞见<span class="gold-text">每一次增长</span></span>
        </h1>
        <p class="hero-desc">
          将地区、季度与品牌销量汇聚为一幅清晰的经营图景。<br />
          从一条记录，到一次准确的决策。
        </p>

        <div class="hero-metrics">
          <div class="metric">
            <strong class="font-display">05</strong>
            <span>品牌矩阵</span>
          </div>
          <i></i>
          <div class="metric">
            <strong class="font-display">04</strong>
            <span>区域市场</span>
          </div>
          <i></i>
          <div class="metric">
            <strong class="font-display">04</strong>
            <span>季度全景</span>
          </div>
        </div>

        <!-- 抽象豪华轿车线稿与地平线光轨 -->
        <div class="hero-car" aria-hidden="true">
          <div class="car-halo"></div>
          <div class="road"></div>
          <svg viewBox="0 0 930 360" fill="none">
            <!-- SVG 定义区：车身、金色描边、车窗、光束四组渐变，以及柔光（softGlow）与描边发光（lineGlow）两个滤镜；
                 下方各图形通过 fill="url(#id)"、filter="url(#id)" 引用这里的定义。 -->
            <defs>
              <linearGradient id="carBody" x1="170" y1="160" x2="790" y2="280" gradientUnits="userSpaceOnUse">
                <stop offset="0" stop-color="#1b2b45" />
                <stop offset=".5" stop-color="#314467" />
                <stop offset="1" stop-color="#101c30" />
              </linearGradient>
              <linearGradient id="carGold" x1="140" y1="150" x2="820" y2="270" gradientUnits="userSpaceOnUse">
                <stop offset="0" stop-color="#f5d992" />
                <stop offset=".42" stop-color="#e4b96f" />
                <stop offset="1" stop-color="#9f6a37" />
              </linearGradient>
              <linearGradient id="glass" x1="330" y1="105" x2="590" y2="180" gradientUnits="userSpaceOnUse">
                <stop offset="0" stop-color="#8ac2ff" stop-opacity=".55" />
                <stop offset=".45" stop-color="#2d4f86" stop-opacity=".8" />
                <stop offset="1" stop-color="#101c30" stop-opacity=".95" />
              </linearGradient>
              <linearGradient id="lightBeam" x1="820" y1="190" x2="930" y2="190" gradientUnits="userSpaceOnUse">
                <stop offset="0" stop-color="#fff2c2" />
                <stop offset="1" stop-color="#fff2c2" stop-opacity="0" />
              </linearGradient>
              <filter id="softGlow" x="-40%" y="-40%" width="180%" height="180%">
                <feGaussianBlur stdDeviation="9" />
              </filter>
              <filter id="lineGlow" x="-20%" y="-50%" width="140%" height="200%">
                <feGaussianBlur stdDeviation="4" result="b" />
                <feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge>
              </filter>
            </defs>
            <!-- 地面阴影和光晕 -->
            <ellipse cx="470" cy="286" rx="350" ry="27" fill="#000" opacity=".55" filter="url(#softGlow)" />
            <ellipse cx="475" cy="269" rx="280" ry="8" fill="#e8b96d" opacity=".2" filter="url(#softGlow)" />
            <!-- 车身 -->
            <path d="M128 238 C136 217 170 207 232 198 L330 142 C378 108 452 96 535 103 C599 108 649 128 706 164 L798 180 C840 188 865 206 875 236 L861 262 L748 264 C740 226 712 202 675 202 C636 202 606 226 598 264 L308 264 C301 226 272 202 236 202 C199 202 171 226 164 262 L132 258 Z" fill="url(#carBody)" stroke="url(#carGold)" stroke-width="2.2" stroke-linejoin="round" />
            <!-- 车顶高光 -->
            <path d="M232 198 C290 178 330 140 380 121 C433 101 505 99 555 108" stroke="url(#carGold)" stroke-width="3" stroke-linecap="round" opacity=".75" filter="url(#lineGlow)" />
            <!-- 车窗 -->
            <path d="M347 165 L384 131 C428 111 481 106 523 111 L546 163 L402 172 Z" fill="url(#glass)" stroke="rgba(232,192,120,.48)" stroke-width="1.2" />
            <path d="M540 115 L574 120 C610 127 640 143 668 164 L565 165 Z" fill="url(#glass)" stroke="rgba(232,192,120,.4)" stroke-width="1.2" />
            <path d="M530 112 L528 164" stroke="#0b1320" stroke-width="4" opacity=".85" />
            <!-- 腰线与门缝 -->
            <path d="M218 210 C340 197 530 193 790 188" stroke="#f2d28b" stroke-width="1.4" opacity=".58" />
            <path d="M413 176 C414 198 413 221 412 242" stroke="#07101c" stroke-width="3" opacity=".7" />
            <path d="M570 170 C571 195 571 221 573 245" stroke="#07101c" stroke-width="3" opacity=".7" />
            <path d="M750 207 L800 211" stroke="#e7bd73" stroke-width="2.5" stroke-linecap="round" opacity=".8" />
            <!-- 车灯 -->
            <path d="M804 186 C825 192 843 201 856 215 L825 219 L785 201 Z" fill="#fff0b8" filter="url(#lineGlow)" />
            <path d="M856 215 L930 179 L930 226 Z" fill="url(#lightBeam)" opacity=".8" filter="url(#softGlow)" />
            <path d="M145 219 L190 211 L210 223 L147 231 Z" fill="#ff665f" filter="url(#lineGlow)" />
            <!-- 轮毂 -->
            <g>
              <circle cx="236" cy="250" r="48" fill="#070d17" stroke="#17253d" stroke-width="6" />
              <circle cx="236" cy="250" r="33" fill="none" stroke="url(#carGold)" stroke-width="3.2" />
              <circle cx="236" cy="250" r="10" fill="url(#carGold)" />
              <path d="M236 218 V229 M236 271 V282 M204 250 H215 M257 250 H268 M214 228 L222 236 M250 264 L258 272 M258 228 L250 236 M222 264 L214 272" stroke="#e8c078" stroke-width="2.2" stroke-linecap="round" opacity=".85" />
            </g>
            <g>
              <circle cx="675" cy="250" r="50" fill="#070d17" stroke="#17253d" stroke-width="6" />
              <circle cx="675" cy="250" r="34" fill="none" stroke="url(#carGold)" stroke-width="3.2" />
              <circle cx="675" cy="250" r="10" fill="url(#carGold)" />
              <path d="M675 217 V228 M675 272 V283 M642 250 H653 M697 250 H708 M652 227 L660 235 M690 265 L698 273 M698 227 L690 235 M660 265 L652 273" stroke="#e8c078" stroke-width="2.2" stroke-linecap="round" opacity=".85" />
            </g>
            <!-- 地面反射 -->
            <path d="M170 302 C330 315 600 316 805 298" stroke="url(#carGold)" stroke-width="1.5" opacity=".32" />
            <path d="M270 320 C430 328 600 327 740 317" stroke="url(#carGold)" stroke-width="1" opacity=".18" />
          </svg>
        </div>
      </section>

      <!-- 登录面板：外层负责对齐与入场动画，内层 login-card 是深色半透明玻璃质感卡片。 -->
      <section class="login-panel">
        <div class="login-card" :class="{ shake }">
          <!-- 卡片高光装饰层；shake 为真时外层挂上同名类，播放左右抖动动画反馈登录失败。 -->
          <div class="card-shine"></div>
          <div class="card-top">
            <span class="eyebrow">WELCOME BACK</span>
            <span class="secure-pill"><el-icon><Lock /></el-icon> SECURE ACCESS</span>
          </div>
          <h2>登录销售数据中枢</h2>
          <p class="card-sub">使用系统账号进入，探索属于你的销售全景。</p>

          <!-- 登录表单：submit.prevent 拦截浏览器原生提交（避免刷新页面）并调用 submit；autocomplete="on" 允许浏览器自动填充。 -->
          <form @submit.prevent="submit" autocomplete="on">
            <!-- 账号输入：v-model 双向绑定 form.username，外层 field-box 提供图标与边框样式，失焦前的输入内容实时写回表单。 -->
            <label class="field-label" for="username">账号</label>
            <div class="field-box">
              <el-icon class="field-icon" :size="19"><User /></el-icon>
              <input id="username" v-model="form.username" name="username" type="text" placeholder="请输入用户名" autocomplete="username" maxlength="50" />
            </div>

            <!-- 凭据输入：v-model 绑定表单字段；输入框类型随 showPassword 在掩码与明文之间切换，
                 右侧眼睛按钮点击后取反 showPassword，并同步切换 View / Hide 图标与 title 提示。 -->
            <label class="field-label" for="password">密码</label>
            <div class="field-box">
              <el-icon class="field-icon" :size="19"><Key /></el-icon>
              <input id="password" v-model="form.password" name="password" :type="showPassword ? 'text' : 'password'" placeholder="请输入密码" autocomplete="current-password" maxlength="50" />
              <button type="button" class="eye-btn" :title="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword">
                <el-icon :size="18"><component :is="showPassword ? 'View' : 'Hide'" /></el-icon>
              </button>
            </div>

            <!-- 错误提示：errorText 非空时渲染，由 error-fade 过渡负责淡入淡出，显示警告图标和后端/校验错误文字。 -->
            <transition name="error-fade">
              <div v-if="errorText" class="login-error">
                <el-icon><WarningFilled /></el-icon>
                <span>{{ errorText }}</span>
              </div>
            </transition>

            <!-- 提交按钮：原生 button type="submit"，loading 时禁用并显示旋转圈和“正在验证身份…”，
                 非 loading 时显示进入文案与右箭头；btn-sweep 是周期性扫过的高光装饰。 -->
            <button type="submit" class="enter-btn" :class="{ loading }" :disabled="loading">
              <span v-if="loading" class="spinner"></span>
              <span>{{ loading ? '正在验证身份…' : '进入数据中枢' }}</span>
              <el-icon v-if="!loading" class="enter-arrow" :size="19"><Right /></el-icon>
              <span class="btn-sweep"></span>
            </button>
          </form>

          <!-- 演示账号区：管理员与销售员两个按钮分别调用 fillAccount('admin') / fillAccount('sales')，
               点击后只把对应演示信息填入上方表单并给出提示，不会自动提交登录。 -->
          <div class="demo-box">
            <div class="demo-title">
              <span>演示账号 · 点击快速填入</span>
              <i></i>
            </div>
            <div class="demo-options">
              <button type="button" class="demo-account admin" @click="fillAccount('admin')">
                <span class="demo-avatar"><el-icon><Monitor /></el-icon></span>
                <span class="demo-copy"><strong>管理员</strong><small>admin</small></span>
                <span class="demo-arrow"><el-icon><Right /></el-icon></span>
              </button>
              <button type="button" class="demo-account sales" @click="fillAccount('sales')">
                <span class="demo-avatar"><el-icon><Sell /></el-icon></span>
                <span class="demo-copy"><strong>销售员</strong><small>sales</small></span>
                <span class="demo-arrow"><el-icon><Right /></el-icon></span>
              </button>
            </div>
          </div>

          <!-- 卡片底部说明：提示登录凭证有效期与保护方式。 -->
          <div class="card-foot">
            <el-icon><CircleCheck /></el-icon>
            登录凭证有效期为 2 小时，密码经过加密保护
          </div>
        </div>
      </section>
    </main>

    <!-- 页脚：左侧英文品牌名，右侧版权与系统名称，均为静态展示文字。 -->
    <footer class="login-footer">
      <span>ETHER AUTO · SALES INTELLIGENCE</span>
      <span>© 2026 以太汽车销售管理系统</span>
    </footer>
  </div>
</template>

<script>
// 普通脚本块（非 setup）与上面的组合式脚本可以共存。这里用选项式 API 的 data 补充一个界面状态：
// showPassword 为 false 时口令输入框用掩码显示，为 true 时显示为普通文本；模板中的眼睛按钮负责取反。
export default {
  data() {
    return { showPassword: false }
  }
}
</script>

<style scoped>
/* 登录场景根容器：最小高度铺满视口，纵向弹性布局，深蓝夜色背景配浅色文字；overflow: hidden 裁掉超出视口的装饰光晕与速度线，isolation 创建独立层叠上下文，让负 z-index 的背景层仍位于内容之后。 */
.login-scene {
  position: relative;
  width: 100%;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  color: #f2f5fb;
  background: #050a14;
  isolation: isolate;
}

/* 极光背景层：三个大尺寸高斯模糊色斑（左上蓝色、右侧暖金、底部蓝色），使用负 z-index 置于内容后方且不接收鼠标事件；前两个分别缓慢左右漂移。 */
.aurora {
  position: absolute;
  z-index: -3;
  border-radius: 50%;
  filter: blur(90px);
  opacity: 0.55;
  pointer-events: none;
}
.aurora-a {
  width: 780px;
  height: 620px;
  left: -170px;
  top: -250px;
  background: radial-gradient(circle, rgba(34, 88, 165, 0.72), transparent 66%);
  animation: driftA 12s ease-in-out infinite alternate;
}
.aurora-b {
  width: 640px;
  height: 540px;
  right: -180px;
  top: 6%;
  background: radial-gradient(circle, rgba(178, 122, 60, 0.38), transparent 68%);
  animation: driftB 14s ease-in-out infinite alternate;
}
.aurora-c {
  width: 700px;
  height: 500px;
  left: 32%;
  bottom: -330px;
  background: radial-gradient(circle, rgba(32, 102, 156, 0.5), transparent 70%);
}
/* 网格纹理层：用横向与纵向两组 1px 半透明蓝线组成 64px 网格，再用径向遮罩让网格只在画面中部偏上可见、四周渐隐。 */
.noise-grid {
  position: absolute;
  inset: 0;
  z-index: -2;
  background-image:
    linear-gradient(rgba(138, 173, 224, 0.055) 1px, transparent 1px),
    linear-gradient(90deg, rgba(138, 173, 224, 0.055) 1px, transparent 1px);
  background-size: 64px 64px;
  mask-image: radial-gradient(ellipse at 50% 35%, black 15%, transparent 78%);
  pointer-events: none;
}
/* 星点层：铺满全屏且不拦截鼠标；每个 i 由模板行内样式定位和设定动画，默认是带金色光晕的小圆点，由 twinkle 关键帧循环放大变亮再恢复。 */
.stars {
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
}
.stars i {
  position: absolute;
  border-radius: 50%;
  background: #ffe2a0;
  box-shadow: 0 0 8px rgba(255, 226, 160, 0.8);
  opacity: 0.2;
  animation: twinkle 5s ease-in-out infinite;
}
/* 速度线装饰：细长的金色渐变线整体倾斜 -13°，从屏幕左侧外循环飞向右侧外，三条线通过不同 top、延迟和时长错开出现，营造流动感。 */
.speed-line {
  position: absolute;
  z-index: -1;
  height: 1px;
  width: 38%;
  left: -40%;
  background: linear-gradient(90deg, transparent, rgba(255, 222, 157, 0.65), transparent);
  transform: rotate(-13deg);
  animation: fly 8s linear infinite;
  opacity: 0.45;
}
.line-1 { top: 39%; animation-delay: 1s; }
.line-2 { top: 55%; width: 26%; animation-delay: 4s; animation-duration: 10s; }
.line-3 { top: 68%; width: 20%; animation-delay: 6.2s; animation-duration: 7s; }

/* 背景动画关键帧：driftA / driftB 让两块极光缓慢平移并轻微缩放；twinkle 控制星点透明度与缩放；fly 控制速度线从左侧飞到右侧并在两端淡出。 */
@keyframes driftA { from { transform: translate3d(0, 0, 0) scale(1); } to { transform: translate3d(70px, 36px, 0) scale(1.08); } }
@keyframes driftB { from { transform: translate3d(0, 0, 0); } to { transform: translate3d(-64px, 40px, 0); } }
@keyframes twinkle { 0%, 100% { opacity: 0.12; transform: scale(0.8); } 50% { opacity: 0.85; transform: scale(1.35); } }
@keyframes fly { 0% { left: -45%; opacity: 0; } 18% { opacity: 0.6; } 55% { opacity: 0.3; } 100% { left: 112%; opacity: 0; } }

/* 页头：最大宽度 1420px 居中，两端对齐；右侧的 header-pill 是带金色细边框和毛玻璃效果的英文胶囊，pulse-dot 是带呼吸动画的青绿色在线圆点。 */
.login-header {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 1420px;
  margin: 0 auto;
  padding: 34px 48px 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.header-pill {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  height: 34px;
  padding: 0 16px;
  border: 1px solid rgba(232, 192, 120, 0.17);
  border-radius: 999px;
  color: rgba(232, 213, 174, 0.72);
  background: rgba(255, 255, 255, 0.035);
  font-family: var(--font-display);
  font-size: 10px;
  letter-spacing: 0.16em;
  backdrop-filter: blur(8px);
}
.pulse-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #62dbba;
  box-shadow: 0 0 0 4px rgba(98, 219, 186, 0.12), 0 0 10px rgba(98, 219, 186, 0.75);
  animation: pulseSoft 2s infinite;
}

/* 主体网格：最大宽度 1420px 居中，两列分别为按 1.25fr 伸缩的宣传区（最小宽度 0）和限制在 380～450px 的登录面板，垂直居中对齐，两栏间距随视口在 34px～96px 之间缩放。 */
.login-main {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 1420px;
  margin: 0 auto;
  padding: 14px 48px 24px;
  flex: 1;
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(380px, 450px);
  align-items: center;
  gap: clamp(34px, 5vw, 96px);
}

/* 左侧宣传区：保持最小高度并留出顶部内边距，首次进入时由 heroIn 动画从左侧 28px 淡入到原位。 */
.hero-panel {
  position: relative;
  min-height: 615px;
  padding-top: 36px;
  animation: heroIn 0.9s cubic-bezier(0.22, 1, 0.36, 1) both;
}
@keyframes heroIn { from { opacity: 0; transform: translateX(-28px); } to { opacity: 1; transform: translateX(0); } }

.hero-kicker {
  display: flex;
  align-items: center;
  gap: 13px;
  color: #d6b479;
  font-family: var(--font-display);
  font-size: 11px;
  letter-spacing: 0.24em;
}
.k-line {
  display: inline-block;
  width: 36px;
  height: 1px;
  background: linear-gradient(90deg, #e8c078, transparent);
}
/* 宣传文案排版：眉题为金色大写字母配左侧短线；大标题上下两行分别为细体与粗体，其中“每一次增长”用金色渐变裁切到文字；说明段落为浅蓝灰；三组指标数字与竖向分隔线横向排列；汽车插画随后出现。 */
.hero-panel h1 {
  margin: 23px 0 20px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-family: var(--font-display);
  font-weight: 300;
  line-height: 1.15;
  letter-spacing: 0.015em;
}
.hero-thin {
  font-size: clamp(44px, 5vw, 76px);
  color: #f3f6fc;
}
.hero-bold {
  font-size: clamp(48px, 5.4vw, 84px);
  font-weight: 700;
  color: #f6f8fc;
}
.gold-text {
  margin-left: 0.12em;
  background: linear-gradient(100deg, #fff1c5 0%, #e8bf75 42%, #b37a41 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  filter: drop-shadow(0 6px 24px rgba(218, 164, 86, 0.22));
}
.hero-desc {
  margin: 0;
  color: rgba(202, 213, 231, 0.64);
  font-size: 15.5px;
  line-height: 1.95;
  letter-spacing: 0.04em;
}
.hero-metrics {
  display: flex;
  align-items: center;
  gap: 28px;
  margin-top: 30px;
}
.hero-metrics > i {
  width: 1px;
  height: 35px;
  background: linear-gradient(transparent, rgba(232, 192, 120, 0.32), transparent);
}
.metric {
  display: flex;
  align-items: baseline;
  gap: 9px;
}
.metric strong {
  color: #f4db9e;
  font-size: 29px;
  font-weight: 600;
  letter-spacing: 0.04em;
}
.metric span {
  color: rgba(199, 211, 230, 0.58);
  font-size: 12px;
  letter-spacing: 0.08em;
}
/* 汽车插画容器：宽度最多 870px，略宽于父栏并向左偏移，带延迟 0.18s 的 carIn 入场动画；SVG 线稿本身有投影，背后的 car-halo 是模糊金色光晕，road 是一条地平线渐变与下方的蓝色线条，全部是纯装饰。 */
.hero-car {
  position: relative;
  width: min(113%, 870px);
  margin: 8px 0 0 -36px;
  animation: carIn 1.1s 0.18s cubic-bezier(0.22, 1, 0.36, 1) both;
}
@keyframes carIn { from { opacity: 0; transform: translateY(28px) translateX(-14px); } to { opacity: 1; transform: translateY(0) translateX(0); } }
.hero-car svg {
  position: relative;
  z-index: 2;
  width: 100%;
  display: block;
  filter: drop-shadow(0 24px 30px rgba(0, 0, 0, 0.52));
}
.car-halo {
  position: absolute;
  z-index: 0;
  left: 28%;
  right: 8%;
  bottom: 12%;
  height: 36%;
  border-radius: 50%;
  background: radial-gradient(ellipse, rgba(232, 192, 120, 0.22), transparent 68%);
  filter: blur(24px);
}
.road {
  position: absolute;
  z-index: 1;
  left: 1%;
  right: -12%;
  bottom: 8%;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(232, 192, 120, 0.55) 30%, rgba(232, 192, 120, 0.15) 75%, transparent);
  box-shadow: 0 24px 0 rgba(103, 145, 200, 0.11);
}

/* 右侧登录面板：靠右对齐，并在 0.12s 延迟后播放 cardIn 入场动画（淡入、上移并轻微放大）。 */
.login-panel {
  display: flex;
  justify-content: flex-end;
  animation: cardIn 0.85s 0.12s cubic-bezier(0.22, 1, 0.36, 1) both;
}
@keyframes cardIn { from { opacity: 0; transform: translateY(26px) scale(0.985); } to { opacity: 1; transform: translateY(0) scale(1); } }
/* 登录卡片：深蓝半透明渐变底、28px 圆角、金色细边框、大范围投影和毛玻璃模糊；card-shine 在其上叠一层金色光斑与斜向高光，除高光外的直接子元素都被提到 z-index: 1 以保证内容可读。 */
.login-card {
  position: relative;
  width: 100%;
  max-width: 450px;
  padding: 34px 36px 28px;
  border-radius: 28px;
  overflow: hidden;
  background: linear-gradient(155deg, rgba(23, 37, 61, 0.86), rgba(10, 18, 32, 0.93));
  border: 1px solid rgba(232, 192, 120, 0.2);
  box-shadow: 0 42px 90px rgba(0, 0, 0, 0.55), inset 0 1px 0 rgba(255, 255, 255, 0.075);
  backdrop-filter: blur(24px);
}
.card-shine {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    radial-gradient(420px 180px at 85% -8%, rgba(232, 192, 120, 0.15), transparent 68%),
    linear-gradient(120deg, rgba(255, 255, 255, 0.055), transparent 34%);
}
.login-card > *:not(.card-shine) {
  position: relative;
  z-index: 1;
}
/* 抖动反馈：给卡片加上 shake 类后播放 0.46s 的左右往复位移动画（shake 关键帧），用于登录失败提示。 */
.shake { animation: shake 0.46s ease; }
@keyframes shake { 0%, 100% { transform: translateX(0); } 20% { transform: translateX(-7px); } 40% { transform: translateX(6px); } 60% { transform: translateX(-4px); } 80% { transform: translateX(3px); } }
/* 卡片内容区：顶部一行是欢迎眉题与绿色安全胶囊；其下为标题和副标题；表单标签、输入容器、错误条、主按钮、演示账号入口与底部说明依次纵向排列。 */
.card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 15px;
}
.eyebrow {
  color: #deb876;
  font-family: var(--font-display);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.24em;
}
.secure-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 9px;
  border-radius: 999px;
  font-family: var(--font-display);
  font-size: 8.5px;
  letter-spacing: 0.11em;
  color: rgba(154, 229, 204, 0.86);
  background: rgba(73, 192, 155, 0.09);
  border: 1px solid rgba(91, 208, 172, 0.15);
}
.login-card h2 {
  margin: 0 0 9px;
  font-family: var(--font-display);
  font-size: 29px;
  font-weight: 650;
  letter-spacing: 0.03em;
  color: #f9fafd;
}
.card-sub {
  margin: 0 0 26px;
  color: rgba(191, 205, 226, 0.56);
  font-size: 13px;
  letter-spacing: 0.02em;
}
.field-label {
  display: block;
  margin: 0 0 8px 2px;
  color: rgba(220, 229, 242, 0.78);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.06em;
}
/* 输入框容器：深色半透明底、14px 圆角、细边框，内部横排金色图标、透明原生输入框和右侧显隐按钮；容器获得焦点（focus-within）时边框变金并叠加外发光；placeholder 为低透明度浅蓝灰，浏览器自动填充时用超长背景过渡保持文字浅色。 */
.field-box {
  position: relative;
  height: 52px;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  border-radius: 14px;
  background: rgba(5, 10, 20, 0.5);
  border: 1px solid rgba(160, 182, 217, 0.16);
  transition: border-color 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}
.field-box:focus-within {
  background: rgba(5, 10, 20, 0.7);
  border-color: rgba(232, 192, 120, 0.7);
  box-shadow: 0 0 0 4px rgba(232, 192, 120, 0.075), inset 0 1px 5px rgba(0, 0, 0, 0.24);
}
.field-icon {
  margin: 0 10px 0 16px;
  color: rgba(232, 192, 120, 0.76);
  flex: none;
}
.field-box input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: 0;
  color: #f5f7fb;
  background: transparent;
  font-size: 14.5px;
  letter-spacing: 0.02em;
}
.field-box input::placeholder {
  color: rgba(169, 184, 207, 0.34);
}
.field-box input:-webkit-autofill {
  -webkit-text-fill-color: #f5f7fb;
  transition: background-color 9999s ease-in-out 0s;
}
.eye-btn {
  width: 46px;
  height: 100%;
  border: 0;
  background: transparent;
  color: rgba(187, 204, 229, 0.48);
  cursor: pointer;
  display: grid;
  place-items: center;
  transition: color 0.2s;
}
.eye-btn:hover { color: #f2d495; }
/* 登录错误条与过渡：半透明红底、浅红文字、细红边框，左侧带警告图标；error-fade 使它在出现和消失时淡入淡出并轻微上下位移。 */
.login-error {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: -5px 0 15px;
  padding: 9px 12px;
  border-radius: 10px;
  color: #ffc0c0;
  background: rgba(214, 91, 91, 0.14);
  border: 1px solid rgba(214, 91, 91, 0.24);
  font-size: 12.5px;
}
.error-fade-enter-active, .error-fade-leave-active { transition: all 0.22s ease; }
.error-fade-enter-from, .error-fade-leave-to { opacity: 0; transform: translateY(-5px); }
/* 主登录按钮：全宽 53px 高的金色渐变圆角按钮，深色加粗文字与投影；悬停时上移 2px 并变亮，禁用（加载中）时为等待光标；悬停时箭头右移；btn-sweep 是周期性从左向右扫过的高光条，spinner 是加载时旋转的双色圆环。 */
.enter-btn {
  position: relative;
  width: 100%;
  height: 53px;
  margin-top: 4px;
  border: 0;
  border-radius: 14px;
  overflow: hidden;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #21180a;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.08em;
  background: linear-gradient(105deg, #f6dca3 0%, #e8bb6e 46%, #c88f4a 100%);
  box-shadow: 0 14px 30px rgba(196, 139, 66, 0.26), inset 0 1px 0 rgba(255, 255, 255, 0.5);
  transition: transform 0.2s ease, box-shadow 0.2s ease, filter 0.2s ease;
}
.enter-btn:hover:not(:disabled) {
  transform: translateY(-2px);
  filter: brightness(1.06);
  box-shadow: 0 18px 36px rgba(196, 139, 66, 0.36), inset 0 1px 0 rgba(255, 255, 255, 0.55);
}
.enter-btn:active:not(:disabled) { transform: translateY(0); }
.enter-btn:disabled { cursor: wait; opacity: 0.86; }
.enter-arrow { transition: transform 0.2s ease; }
.enter-btn:hover .enter-arrow { transform: translateX(4px); }
.btn-sweep {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 70px;
  left: -100px;
  transform: skewX(-22deg);
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.46), transparent);
  animation: sweep 4.8s ease-in-out infinite;
}
@keyframes sweep { 0%, 58% { left: -100px; } 100% { left: 120%; } }
.spinner {
  width: 17px;
  height: 17px;
  border-radius: 50%;
  border: 2px solid rgba(33, 24, 10, 0.24);
  border-top-color: #21180a;
  animation: spin 0.8s linear infinite;
}
/* 演示账号区：标题行左侧文字、右侧渐隐分隔线；下方两列按钮，每项含金色图标底座、角色名称与账号小字、右侧箭头；悬停时轻微上浮并出现金色边框与底色。 */
.demo-box {
  margin-top: 23px;
}
.demo-title {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  color: rgba(179, 195, 219, 0.48);
  font-size: 11px;
  letter-spacing: 0.05em;
  white-space: nowrap;
}
.demo-title i {
  flex: 1;
  height: 1px;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.09), transparent);
}
.demo-options {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 11px;
}
.demo-account {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 10px 10px;
  border-radius: 13px;
  text-align: left;
  color: #e5edf9;
  cursor: pointer;
  background: rgba(255, 255, 255, 0.035);
  border: 1px solid rgba(167, 189, 222, 0.12);
  transition: all 0.2s ease;
}
.demo-account:hover {
  background: rgba(232, 192, 120, 0.08);
  border-color: rgba(232, 192, 120, 0.34);
  transform: translateY(-2px);
}
.demo-avatar {
  width: 31px;
  height: 31px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 10px;
  color: #f2d38e;
  background: rgba(232, 192, 120, 0.1);
}
.demo-copy {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.demo-copy strong { font-size: 12px; font-weight: 600; }
.demo-copy small { color: rgba(172, 190, 214, 0.5); font-size: 10.5px; font-family: Consolas, monospace; }
.demo-arrow { color: rgba(232, 192, 120, 0.45); display: grid; }
/* 卡片底注与页脚：底注居中显示绿色对勾图标和浅色小字，上方有细分隔线；.login-footer 是页面最底部的两端对齐信息条，使用很小的展示字体、宽字距和低透明度灰蓝文字。 */
.card-foot {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 22px;
  padding-top: 17px;
  border-top: 1px solid rgba(255, 255, 255, 0.065);
  color: rgba(176, 193, 218, 0.42);
  font-size: 11px;
  letter-spacing: 0.02em;
}
.card-foot .el-icon { color: rgba(109, 211, 182, 0.65); }
.login-footer {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 1420px;
  margin: 0 auto;
  padding: 0 48px 24px;
  display: flex;
  justify-content: space-between;
  color: rgba(165, 183, 211, 0.34);
  font-family: var(--font-display);
  font-size: 9.5px;
  letter-spacing: 0.14em;
}

/* 中等宽度（≤1120px）：主体改为左自适应 + 右侧 420px 固定登录栏，缩小栏间距与左右内边距，并适当收窄标题字号与插画宽度。 */
@media (max-width: 1120px) {
  .login-main { grid-template-columns: 1fr 420px; gap: 28px; padding-left: 32px; padding-right: 32px; }
  .login-header, .login-footer { padding-left: 32px; padding-right: 32px; }
  .hero-car { width: 112%; margin-left: -30px; }
  .hero-bold { font-size: 54px; }
  .hero-thin { font-size: 48px; }
}
/* 平板/窄窗口（≤900px）：主体改为单列，隐藏汽车插画与页头胶囊，宣传区居中显示并隐藏说明文字的换行符，登录卡片居中；页脚改为纵向居中排列。 */
@media (max-width: 900px) {
  .login-main { grid-template-columns: 1fr; padding-top: 26px; justify-items: center; }
  .hero-panel { min-height: auto; text-align: center; padding-top: 8px; width: 100%; }
  .hero-kicker, .hero-metrics { justify-content: center; }
  .hero-car { display: none; }
  .hero-desc br { display: none; }
  .login-panel { justify-content: center; }
  .header-pill { display: none; }
  .login-main { gap: 26px; }
  .login-footer { flex-direction: column; gap: 6px; align-items: center; padding-top: 16px; }
}
/* 手机宽度（≤520px）：进一步收紧页头、主体与卡片内边距，缩小标题与说明字号，演示账号按钮由两列改为单列。 */
@media (max-width: 520px) {
  .login-header { padding: 24px 20px 0; }
  .login-main { padding: 22px 16px 20px; }
  .hero-thin { font-size: 38px; }
  .hero-bold { font-size: 42px; }
  .hero-desc { font-size: 13px; }
  .login-card { padding: 28px 22px 24px; border-radius: 24px; }
  .demo-options { grid-template-columns: 1fr; }
}
</style>
