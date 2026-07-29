<template>
  <div class="app-layout">
    <!-- 背景装饰 -->
    <div class="bg-decor">
      <div class="bg-blob bg-blob-1"></div>
      <div class="bg-blob bg-blob-2"></div>
      <div class="bg-blob bg-blob-3"></div>
    </div>

    <!-- ====== Hover 展开侧边栏：历史记录 ====== -->
    <aside class="history-sidebar">
      <div class="sidebar-tab">
        <span class="sidebar-icon">📋</span>
        <span class="sidebar-vlabel">历史</span>
      </div>
      <div class="sidebar-body">
        <h3>📋 历史辩论</h3>
        <button
          class="sidebar-refresh"
          title="刷新历史记录"
          @click="loadHistory"
        >↻ 刷新</button>
        <div v-if="history.length === 0" class="sidebar-empty">暂无记录，开始一场辩论吧</div>
        <div
          v-for="r in history"
          :key="r.id"
          class="sidebar-card"
          :class="{ 'sidebar-card--active': selectedRecord?.id === r.id }"
          @click="selectRecord(r)"
        >
          <div class="sidebar-topic">{{ r.topic }}</div>
          <div class="sidebar-meta">
            {{ r.totalRounds }} 轮 · 投票：<b>{{ r.vote === 'PRO' ? '正方胜' : '反方胜' }}</b>
          </div>
          <div class="sidebar-date">{{ r.createdAt?.substring(0, 10) }}</div>
          <div class="sidebar-summary">
            <span class="pro-tag">正方：</span>{{ r.proSummary }}
            <span class="con-tag">反方：</span>{{ r.conSummary }}
          </div>
        </div>
      </div>
    </aside>

    <!-- ====== 主区域 ====== -->
    <div class="main-area">
      <!-- 顶部 -->
      <header class="header">
        <div class="header-icon">⚡</div>
        <h1>AI 辩论场</h1>
        <p>正反方 AI 实时辩论，谁更能说服你？</p>
      </header>

      <main class="main-content">
        <!-- 输入区 -->
        <section class="create-section">
          <div class="form-row">
            <input
              v-model="topic"
              type="text"
              placeholder="输入辩题，如：AI 是否应该取代人类工作"
              :disabled="isDebating"
              @keyup.enter="handleStart"
            />
            <select v-model="rounds" :disabled="isDebating" class="round-select">
              <option :value="1">1 轮</option>
              <option :value="2">2 轮</option>
              <option :value="3">3 轮</option>
            </select>
            <button
              class="btn-start"
              :disabled="isDebating || !topic.trim()"
              @click="handleStart"
            >
              {{ isDebating ? '辩论中...' : '开始辩论' }}
            </button>
          </div>
          <p v-if="error" class="error-msg">{{ error }}</p>
        </section>

        <!-- 历史记录详情 -->
        <section v-if="selectedRecord && !debateInfo.topic" class="history-detail">
          <div class="detail-header">
            <h3>📋 {{ selectedRecord.topic }}</h3>
            <button class="detail-close" @click="closeDetail">✕</button>
          </div>
          <div class="detail-meta">
            <span>{{ selectedRecord.totalRounds }} 轮辩论</span>
            <span>·</span>
            <span>投票：<b>{{ selectedRecord.vote === 'PRO' ? '🏆 正方胜' : selectedRecord.vote === 'CON' ? '🏆 反方胜' : '未投票' }}</b></span>
            <span>·</span>
            <span>{{ selectedRecord.createdAt?.substring(0, 10) }}</span>
          </div>
          <div class="detail-summary-cards">
            <div class="detail-summary-card pro">
              <h4>🟣 正方观点归纳</h4>
              <ul>
                <li v-for="(p, i) in (selectedRecord.proSummary || '').split(/[；;]/).filter(Boolean)" :key="'dp-'+i">{{ p.trim() }}</li>
              </ul>
            </div>
            <div class="detail-summary-card con">
              <h4>🟠 反方观点归纳</h4>
              <ul>
                <li v-for="(c, i) in (selectedRecord.conSummary || '').split(/[；;]/).filter(Boolean)" :key="'dc-'+i">{{ c.trim() }}</li>
              </ul>
            </div>
          </div>
        </section>

        <!-- 聊天辩论区 -->
        <section v-if="debateInfo.topic" class="chat-arena">
          <div class="chat-header">
            <div class="chat-topic">🏛️ {{ debateInfo.topic }}</div>
          </div>

          <div class="chat-messages" ref="msgContainer">
            <!-- 空状态：辩论已开始但辩手还未发言 -->
            <div
              v-if="allMessages.length === 0 && !streamingText"
              class="chat-empty"
            >
              <template v-if="currentRound > 0">
                <div class="thinking-dots">
                  <span></span><span></span><span></span>
                </div>
                <p>{{ currentSide === 'PRO' ? '正方' : '反方' }}辩手正在思考中...</p>
              </template>
              <template v-else>
                <div class="empty-icon">💬</div>
                <p>辩论即将开始，等待双方入场...</p>
              </template>
            </div>

            <!-- 消息列表 -->
            <div
              v-for="(msg, i) in allMessages"
              :key="i"
              :class="['msg-row', msg.side === 'PRO' ? 'msg-left' : 'msg-right']"
            >
              <div :class="['avatar', msg.side === 'PRO' ? 'avatar-pro' : 'avatar-con']">
                {{ msg.side === 'PRO' ? '正' : '反' }}
              </div>
              <div class="msg-body">
                <div class="msg-sender">
                  {{ msg.side === 'PRO' ? '正方' : '反方' }}
                  <span v-if="msg.type === 'streaming'" class="typing-dot">发言中</span>
                </div>
                <div :class="['bubble', msg.side === 'PRO' ? 'bubble-pro' : 'bubble-con', { 'bubble-streaming': msg.type === 'streaming' }]">
                  {{ msg.content }}<span v-if="msg.type === 'streaming'" class="cursor">|</span>
                </div>
              </div>
            </div>

            <!-- 归纳中 -->
            <div v-if="isSummarizing" class="system-notice">
              <span class="spinner"></span> 正在归纳双方论点...
            </div>
          </div>
        </section>

        <!-- 辩论结束：归纳 + 投票 -->
        <section v-if="isComplete" class="result-section">
          <h3>⚖️ 辩论结束 · 论点归纳</h3>
          <div class="summary-cards">
            <div class="summary-card pro">
              <h4>🟣 正方观点</h4>
              <ul>
                <li v-for="(p, i) in summary.pro.split(/[；;]/).filter(Boolean)" :key="'sp-'+i">{{ p.trim() }}</li>
              </ul>
            </div>
            <div class="summary-card con">
              <h4>🟠 反方观点</h4>
              <ul>
                <li v-for="(c, i) in summary.con.split(/[；;]/).filter(Boolean)" :key="'sc-'+i">{{ c.trim() }}</li>
              </ul>
            </div>
          </div>

          <div v-if="!savedVote" class="vote-section">
            <p>你认为哪方更胜一筹？</p>
            <button class="btn-vote pro" @click="handleVote('PRO')">🏆 支持正方</button>
            <button class="btn-vote con" @click="handleVote('CON')">🏆 支持反方</button>
          </div>
          <div v-else class="voted-hint">
            ✅ 你已投票：{{ savedVote === 'PRO' ? '正方' : '反方' }}胜
          </div>

          <button class="btn-new" @click="handleNewDebate">🔄 开始新辩论</button>
        </section>
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, watch } from 'vue'
import { useDebate } from './composables/useDebate.js'
import { fetchHistory } from './services/api.js'

const {
  isDebating, debateInfo, currentRound, currentSide,
  streamingText, proSpeeches, conSpeeches,
  summary, isSummarizing, isComplete, savedVote, error,
  start, vote, reset
} = useDebate()

const topic = ref('')
const rounds = ref(3)
const history = ref([])
const selectedRecord = ref(null)
const msgContainer = ref(null)

// 所有消息按顺序排列（包含流式输出中的消息）
const allMessages = computed(() => {
  const msgs = []
  const totalRounds = debateInfo.value.totalRounds || 0
  if (totalRounds === 0) return msgs

  for (let r = 1; r <= totalRounds; r++) {
    const pro = proSpeeches.find(s => s.roundNumber === r)
    const con = conSpeeches.find(s => s.roundNumber === r)

    if (pro) {
      msgs.push({ type: 'message', side: 'PRO', content: pro.content })
    }
    if (con) {
      msgs.push({ type: 'message', side: 'CON', content: con.content })
    }

    // 如果当前正在流式输出这一轮，追加到列表
    if (currentRound.value === r && streamingText.value) {
      msgs.push({ type: 'streaming', side: currentSide.value, content: streamingText.value })
    }
  }

  // 如果还没到任何轮但有流式输出（第一轮开始时）
  if (currentRound.value === 0 && streamingText.value) {
    msgs.push({ type: 'streaming', side: currentSide.value, content: streamingText.value })
  }
  return msgs
})

// 自动滚到底部
watch(
  () => [streamingText.value, allMessages.value.length],
  () => {
    nextTick(() => {
      if (msgContainer.value) {
        msgContainer.value.scrollTop = msgContainer.value.scrollHeight
      }
    })
  }
)

function handleStart() {
  if (!topic.value.trim()) return
  reset()
  start(topic.value.trim(), rounds.value)
}

function handleVote(choice) {
  vote(choice)
  loadHistory()
}

function handleNewDebate() {
  reset()
  topic.value = ''
  selectedRecord.value = null
}

function selectRecord(record) {
  selectedRecord.value = record
}

function closeDetail() {
  selectedRecord.value = null
}

async function loadHistory() {
  try { history.value = await fetchHistory() } catch {}
}

onMounted(loadHistory)
</script>

<style>
/* ===== 全局重置 ===== */
* { margin: 0; padding: 0; box-sizing: border-box; }

body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;
  color: #2d3436;
  min-height: 100vh;
  background: linear-gradient(135deg, #0f0c29 0%, #302b63 50%, #24243e 100%);
  background-attachment: fixed;
}

/* ===== 背景装饰球 ===== */
.bg-decor { position: fixed; inset: 0; overflow: hidden; pointer-events: none; z-index: 0; }
.bg-blob {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  opacity: 0.15;
}
.bg-blob-1 {
  width: 500px; height: 500px;
  background: #6c5ce7;
  top: -150px; right: -100px;
  animation: float1 20s ease-in-out infinite;
}
.bg-blob-2 {
  width: 400px; height: 400px;
  background: #e17055;
  bottom: -100px; left: -80px;
  animation: float2 25s ease-in-out infinite;
}
.bg-blob-3 {
  width: 350px; height: 350px;
  background: #00cec9;
  top: 50%; left: 50%;
  transform: translate(-50%, -50%);
  animation: float3 18s ease-in-out infinite;
}
@keyframes float1 {
  0%, 100% { transform: translate(0, 0) scale(1); }
  33% { transform: translate(-40px, 30px) scale(1.05); }
  66% { transform: translate(20px, -20px) scale(0.95); }
}
@keyframes float2 {
  0%, 100% { transform: translate(0, 0) scale(1); }
  33% { transform: translate(30px, -25px) scale(1.08); }
  66% { transform: translate(-20px, 20px) scale(0.93); }
}
@keyframes float3 {
  0%, 100% { transform: translate(-50%, -50%) scale(1); }
  50% { transform: translate(-50%, -50%) scale(1.15); }
}

/* ===== 外层布局 ===== */
.app-layout {
  position: relative;
  z-index: 1;
  display: flex;
  height: 100vh;
  overflow: hidden;
}

/* ===== hover 展开侧边栏 ===== */
.history-sidebar {
  position: relative;
  z-index: 10;
  width: 44px;
  min-height: 100vh;
  flex-shrink: 0;
  background: rgba(0, 0, 0, 0.5);
  backdrop-filter: blur(20px);
  border-right: 1px solid rgba(255, 255, 255, 0.06);
  transition: width 0.3s cubic-bezier(0.4, 0, 0.2, 1);
  overflow-x: hidden;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
}

.history-sidebar:hover {
  width: 280px;
}

/* 收起状态下的竖排标签 */
.sidebar-tab {
  min-width: 44px;
  width: 44px;
  padding: 20px 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}
.sidebar-icon {
  font-size: 20px;
  line-height: 1;
}
.sidebar-vlabel {
  writing-mode: vertical-lr;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
  letter-spacing: 4px;
}

/* 展开后的内容区 */
.sidebar-body {
  display: none;
  flex-direction: column;
  gap: 8px;
  padding: 0 14px 20px;
  flex: 1;
  overflow-y: auto;
}
.history-sidebar:hover .sidebar-body {
  display: flex;
}
.history-sidebar:hover .sidebar-tab {
  padding-bottom: 8px;
}

.sidebar-body h3 {
  color: #fff;
  font-size: 15px;
  margin-bottom: 4px;
}

.sidebar-refresh {
  align-self: flex-start;
  padding: 4px 10px;
  border-radius: 6px;
  border: 1px solid rgba(255,255,255,0.12);
  background: rgba(255,255,255,0.06);
  color: rgba(255,255,255,0.5);
  font-size: 11px;
  cursor: pointer;
  transition: .2s;
}
.sidebar-refresh:hover {
  background: rgba(255,255,255,0.12);
  color: #fff;
}

.sidebar-empty {
  color: rgba(255,255,255,0.25);
  font-size: 12px;
  text-align: center;
  padding: 30px 0;
}

.sidebar-card {
  background: rgba(255,255,255,0.05);
  border-radius: 10px;
  padding: 10px 12px;
  border: 1px solid rgba(255,255,255,0.05);
  transition: .2s;
  flex-shrink: 0;
  cursor: pointer;
}
.sidebar-card:hover {
  background: rgba(255,255,255,0.1);
}
.sidebar-card--active {
  background: rgba(108,92,231,0.18);
  border-color: rgba(108,92,231,0.35);
}

.sidebar-topic {
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 4px;
  line-height: 1.4;
}
.sidebar-meta {
  color: rgba(255,255,255,0.35);
  font-size: 11px;
  margin-bottom: 2px;
}
.sidebar-meta b { color: rgba(255,255,255,0.55); }
.sidebar-date {
  color: rgba(255,255,255,0.25);
  font-size: 10px;
  margin-bottom: 4px;
}
.sidebar-summary {
  font-size: 11px;
  color: rgba(255,255,255,0.35);
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.pro-tag { color: #a29bfe; font-weight: 600; }
.con-tag { color: #fab1a0; font-weight: 600; margin-left: 8px; }

/* 侧边栏滚动条 */
.history-sidebar::-webkit-scrollbar { width: 3px; }
.history-sidebar::-webkit-scrollbar-track { background: transparent; }
.history-sidebar::-webkit-scrollbar-thumb {
  background: rgba(255,255,255,0.08);
  border-radius: 3px;
}

/* ===== 主区域 ===== */
.main-area {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
}

/* ===== 顶部 ===== */
.header {
  text-align: center;
  padding: 24px 16px 14px;
  flex-shrink: 0;
}
.header-icon {
  font-size: 36px;
  margin-bottom: 4px;
}
.header h1 {
  font-size: 24px;
  font-weight: 700;
  color: #fff;
  margin-bottom: 4px;
  letter-spacing: 2px;
}
.header p {
  color: rgba(255,255,255,0.5);
  font-size: 12px;
}

/* ===== 主内容区 ===== */
.main-content {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 0 16px 20px;
  overflow-y: auto;
}

/* ===== 输入区 ===== */
.create-section {
  background: rgba(255,255,255,0.08);
  backdrop-filter: blur(16px);
  border: 1px solid rgba(255,255,255,0.12);
  border-radius: 16px;
  padding: 14px 16px;
  flex-shrink: 0;
}
.form-row {
  display: flex;
  gap: 8px;
}
.form-row input {
  flex: 1;
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid rgba(255,255,255,0.15);
  background: rgba(255,255,255,0.1);
  color: #fff;
  font-size: 14px;
  transition: .2s;
}
.form-row input::placeholder { color: rgba(255,255,255,0.35); }
.form-row input:focus {
  outline: none;
  border-color: rgba(108,92,231,0.6);
  background: rgba(255,255,255,0.15);
  box-shadow: 0 0 0 3px rgba(108,92,231,0.15);
}
.form-row input:disabled { opacity: .4; }

.round-select {
  padding: 10px 12px;
  border-radius: 12px;
  border: 1px solid rgba(255,255,255,0.15);
  background: rgba(255,255,255,0.1);
  color: #fff;
  font-size: 13px;
  cursor: pointer;
  transition: .2s;
}
.round-select:focus { outline: none; border-color: rgba(108,92,231,0.6); }
.round-select option { color: #333; background: #fff; }

.btn-start {
  padding: 12px 22px;
  border-radius: 12px;
  border: none;
  background: linear-gradient(135deg, #6c5ce7, #a29bfe);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: .2s;
  box-shadow: 0 4px 15px rgba(108,92,231,0.4);
}
.btn-start:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 6px 20px rgba(108,92,231,0.5);
}
.btn-start:disabled { opacity: .4; cursor: not-allowed; box-shadow: none; }

.error-msg {
  color: #ff7675;
  margin-top: 8px;
  font-size: 13px;
}

/* ===== 聊天区域 ===== */
.chat-arena {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: rgba(255,255,255,0.06);
  backdrop-filter: blur(16px);
  border: 1px solid rgba(255,255,255,0.1);
  border-radius: 16px;
  overflow: hidden;
}

.chat-header {
  padding: 12px 18px;
  border-bottom: 1px solid rgba(255,255,255,0.08);
  text-align: center;
  flex-shrink: 0;
}
.chat-topic {
  font-size: 15px;
  font-weight: 600;
  color: rgba(255,255,255,0.9);
}

/* 消息列表 */
.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.chat-messages::-webkit-scrollbar { width: 4px; }
.chat-messages::-webkit-scrollbar-track { background: transparent; }
.chat-messages::-webkit-scrollbar-thumb {
  background: rgba(255,255,255,0.1);
  border-radius: 4px;
}

.chat-empty {
  text-align: center;
  padding: 60px 0;
  color: rgba(255,255,255,0.3);
}
.empty-icon { font-size: 48px; margin-bottom: 10px; }

/* 思考中动画 */
.thinking-dots {
  display: flex;
  gap: 6px;
  justify-content: center;
  margin-bottom: 10px;
}
.thinking-dots span {
  width: 8px; height: 8px;
  border-radius: 50%;
  background: rgba(255,255,255,0.5);
  animation: dotBounce 1.4s ease-in-out infinite both;
}
.thinking-dots span:nth-child(1) { animation-delay: 0s; }
.thinking-dots span:nth-child(2) { animation-delay: 0.2s; }
.thinking-dots span:nth-child(3) { animation-delay: 0.4s; }
@keyframes dotBounce {
  0%, 80%, 100% { transform: scale(0.6); opacity: 0.3; }
  40% { transform: scale(1); opacity: 1; }
}

/* 消息行 */
.msg-row {
  display: flex;
  gap: 10px;
  animation: msgIn .3s ease;
}
@keyframes msgIn {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: translateY(0); }
}
.msg-left { flex-direction: row; }
.msg-right { flex-direction: row-reverse; }

/* 头像 */
.avatar {
  width: 38px; height: 38px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
  box-shadow: 0 2px 8px rgba(0,0,0,0.2);
}
.avatar-pro {
  background: linear-gradient(135deg, #6c5ce7, #a29bfe);
}
.avatar-con {
  background: linear-gradient(135deg, #e17055, #fab1a0);
}

/* 消息体 */
.msg-body { max-width: 72%; }

.msg-sender {
  font-size: 11px;
  color: rgba(255,255,255,0.45);
  margin-bottom: 4px;
  padding: 0 6px;
}
.msg-left .msg-sender { text-align: left; }
.msg-right .msg-sender { text-align: right; }

.typing-dot {
  font-size: 10px;
  color: #a29bfe;
  margin-left: 6px;
  animation: pulse 1s infinite;
}
@keyframes pulse { 0%,100% { opacity: .4; } 50% { opacity: 1; } }

/* 气泡 */
.bubble {
  padding: 12px 16px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.75;
  word-break: break-word;
  white-space: pre-wrap;
  box-shadow: 0 2px 8px rgba(0,0,0,0.08);
}
.bubble-pro {
  background: rgba(255,255,255,0.92);
  color: #2d3436;
  border-bottom-left-radius: 4px;
}
.bubble-con {
  background: linear-gradient(135deg, #e17055, #d35400);
  color: #fff;
  border-bottom-right-radius: 4px;
}
.bubble-streaming { position: relative; }

.cursor {
  animation: blink 1s infinite;
  color: #a29bfe;
}
@keyframes blink { 0%,50% { opacity: 1; } 51%,100% { opacity: 0; } }

/* 系统提示 */
.system-notice {
  text-align: center;
  padding: 14px;
  color: rgba(255,255,255,0.5);
  font-size: 13px;
}
.spinner {
  display: inline-block;
  width: 16px; height: 16px;
  border: 2px solid rgba(255,255,255,0.15);
  border-top-color: #a29bfe;
  border-radius: 50%;
  animation: spin .8s linear infinite;
  vertical-align: middle;
  margin-right: 6px;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* ===== 结果区 ===== */
.result-section {
  background: rgba(255,255,255,0.08);
  backdrop-filter: blur(16px);
  border: 1px solid rgba(255,255,255,0.12);
  border-radius: 16px;
  padding: 24px 20px;
  flex-shrink: 0;
}
.result-section h3 {
  text-align: center;
  color: #fff;
  font-size: 18px;
  margin-bottom: 16px;
}

.summary-cards {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}
.summary-card {
  padding: 16px;
  border-radius: 14px;
}
.summary-card.pro {
  background: rgba(108,92,231,0.2);
  border: 1px solid rgba(108,92,231,0.3);
}
.summary-card.con {
  background: rgba(225,112,85,0.2);
  border: 1px solid rgba(225,112,85,0.3);
}
.summary-card h4 {
  margin-bottom: 10px;
  font-size: 14px;
  color: rgba(255,255,255,0.9);
}
.summary-card ul { list-style: none; }
.summary-card li {
  font-size: 13px;
  color: rgba(255,255,255,0.7);
  padding: 4px 0;
  line-height: 1.6;
}
.summary-card li::before { content: '• '; color: rgba(255,255,255,0.3); }

.vote-section {
  text-align: center;
  margin-top: 20px;
}
.vote-section p {
  color: rgba(255,255,255,0.55);
  margin-bottom: 12px;
  font-size: 14px;
}
.btn-vote {
  margin: 0 8px;
  padding: 12px 32px;
  border-radius: 12px;
  border: none;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: .2s;
}
.btn-vote.pro {
  background: linear-gradient(135deg, #6c5ce7, #a29bfe);
  color: #fff;
  box-shadow: 0 4px 15px rgba(108,92,231,0.4);
}
.btn-vote.pro:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 24px rgba(108,92,231,0.55);
}
.btn-vote.con {
  background: linear-gradient(135deg, #e17055, #fab1a0);
  color: #fff;
  box-shadow: 0 4px 15px rgba(225,112,85,0.4);
}
.btn-vote.con:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 24px rgba(225,112,85,0.55);
}

.voted-hint {
  text-align: center;
  color: #55efc4;
  margin: 16px 0;
  font-size: 15px;
  font-weight: 600;
}

.btn-new {
  display: block;
  margin: 18px auto 0;
  padding: 10px 28px;
  border-radius: 10px;
  border: 1px solid rgba(255,255,255,0.2);
  background: rgba(255,255,255,0.08);
  color: rgba(255,255,255,0.7);
  font-size: 13px;
  cursor: pointer;
  transition: .2s;
}
.btn-new:hover {
  background: rgba(255,255,255,0.15);
  color: #fff;
}

/* ===== 历史记录详情 ===== */
.history-detail {
  background: rgba(255,255,255,0.08);
  backdrop-filter: blur(16px);
  border: 1px solid rgba(255,255,255,0.12);
  border-radius: 16px;
  padding: 20px 22px;
  flex-shrink: 0;
  animation: msgIn .3s ease;
}

.detail-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 10px;
}
.detail-header h3 {
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  line-height: 1.4;
  flex: 1;
  margin-right: 12px;
}
.detail-close {
  width: 32px; height: 32px;
  border-radius: 8px;
  border: 1px solid rgba(255,255,255,0.15);
  background: rgba(255,255,255,0.06);
  color: rgba(255,255,255,0.55);
  font-size: 14px;
  cursor: pointer;
  transition: .2s;
  flex-shrink: 0;
}
.detail-close:hover {
  background: rgba(255,255,255,0.15);
  color: #fff;
}

.detail-meta {
  display: flex;
  gap: 8px;
  font-size: 12px;
  color: rgba(255,255,255,0.4);
  margin-bottom: 16px;
  flex-wrap: wrap;
}
.detail-meta b { color: rgba(255,255,255,0.65); }

.detail-summary-cards {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.detail-summary-card {
  padding: 14px 16px;
  border-radius: 12px;
}
.detail-summary-card.pro {
  background: rgba(108,92,231,0.15);
  border: 1px solid rgba(108,92,231,0.25);
}
.detail-summary-card.con {
  background: rgba(225,112,85,0.15);
  border: 1px solid rgba(225,112,85,0.25);
}
.detail-summary-card h4 {
  margin-bottom: 8px;
  font-size: 13px;
  color: rgba(255,255,255,0.85);
}
.detail-summary-card ul { list-style: none; }
.detail-summary-card li {
  font-size: 13px;
  color: rgba(255,255,255,0.65);
  padding: 3px 0;
  line-height: 1.65;
}
.detail-summary-card li::before {
  content: '• ';
  color: rgba(255,255,255,0.3);
}

@media (max-width: 500px) {
  .detail-summary-cards { grid-template-columns: 1fr; }
}

/* ===== 响应式 ===== */
@media (max-width: 768px) {
  .history-sidebar {
    width: 0;
    border-right: none;
  }
  .history-sidebar:hover {
    width: 260px;
  }
  .app-layout {
    position: relative;
  }

  .header {
    padding: 18px 12px 10px;
  }
  .header h1 { font-size: 20px; }
  .header-icon { font-size: 28px; }

  .main-content {
    padding: 0 10px 12px;
    gap: 8px;
  }
}

@media (max-width: 500px) {
  .form-row { flex-wrap: wrap; }
  .form-row input { min-width: 100%; }
  .summary-cards { grid-template-columns: 1fr; }
  .msg-body { max-width: 80%; }
}
</style>
