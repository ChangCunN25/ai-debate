import { ref, reactive } from 'vue'
import { startDebate, submitVote } from '../services/api.js'

export function useDebate() {
  const isDebating = ref(false)
  const debateInfo = ref({
    tempId: '',
    topic: '',
    totalRounds: 0
  })
  const currentRound = ref(0)
  const currentSide = ref('')
  const rounds = reactive([])       // [{ roundNumber, pro: '', con: '' }]
  const streamingText = ref('')     // current streaming text
  const proSpeeches = reactive([])  // [{ roundNumber, content }]
  const conSpeeches = reactive([])  // [{ roundNumber, content }]
  const summary = reactive({ pro: '', con: '' })
  const isSummarizing = ref(false)
  const isComplete = ref(false)
  const savedId = ref(null)
  const savedVote = ref('')
  const error = ref('')

  function reset() {
    isDebating.value = false
    debateInfo.value = { tempId: '', topic: '', totalRounds: 0 }
    currentRound.value = 0
    currentSide.value = ''
    rounds.length = 0
    streamingText.value = ''
    proSpeeches.length = 0
    conSpeeches.length = 0
    summary.pro = ''
    summary.con = ''
    isSummarizing.value = false
    isComplete.value = false
    savedId.value = null
    savedVote.value = ''
    error.value = ''
  }

  function handleEvent(event) {
    console.log('Event received:', event.type, event)
    
    switch (event.type) {
      case 'debate-started':
        debateInfo.value = {
          tempId: event.tempId,
          topic: event.topic,
          totalRounds: event.totalRounds
        }
        isDebating.value = true
        for (let i = 1; i <= event.totalRounds; i++) {
          rounds.push({ roundNumber: i, pro: '', con: '' })
        }
        break

      case 'round-started':
        currentRound.value = event.roundNumber
        currentSide.value = event.side
        streamingText.value = ''
        break

      case 'token':
        streamingText.value += event.content
        break

      case 'speech-completed':
        if (event.side === 'PRO') {
          const r = rounds.find(r => r.roundNumber === event.roundNumber)
          if (r) r.pro = event.content
          proSpeeches.push({ roundNumber: event.roundNumber, content: event.content })
        } else {
          const r = rounds.find(r => r.roundNumber === event.roundNumber)
          if (r) r.con = event.content
          conSpeeches.push({ roundNumber: event.roundNumber, content: event.content })
        }
        streamingText.value = ''
        break

      case 'round-completed':
        currentSide.value = ''
        break

      case 'summarizing':
        isSummarizing.value = true
        break

      case 'debate-completed':
        summary.pro = event.proSummary || ''
        summary.con = event.conSummary || ''
        isSummarizing.value = false
        isComplete.value = true
        isDebating.value = false
        currentSide.value = ''
        streamingText.value = ''
        break

      case 'saved':
        savedId.value = event.id
        savedVote.value = event.vote
        break

      case 'error':
        error.value = event.message || '未知错误'
        isDebating.value = false
        break
    }
  }

  function start(topic, roundsCount) {
    reset()
    isDebating.value = true
    startDebate(
      topic,
      roundsCount,
      handleEvent,
      (errMsg) => { error.value = errMsg; isDebating.value = false },
      () => { isDebating.value = false }
    )
  }

  function vote(choice) {
    if (!debateInfo.value.tempId) return
    submitVote(debateInfo.value.tempId, choice).then(res => {
      if (res.success) {
        savedId.value = debateInfo.value.tempId
        savedVote.value = choice
      }
    })
  }

  return {
    isDebating,
    debateInfo,
    currentRound,
    currentSide,
    rounds,
    streamingText,
    proSpeeches,
    conSpeeches,
    summary,
    isSummarizing,
    isComplete,
    savedVote,
    error,
    start,
    vote,
    reset
  }
}
