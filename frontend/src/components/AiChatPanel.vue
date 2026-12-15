<script setup>
import { ref } from 'vue'
import { Marked } from 'marked'
import {
  BotIcon,
  CheckCircle2Icon,
  ListTodoIcon,
  QuoteIcon,
  SendIcon,
  SparklesIcon,
  SquareIcon,
  Trash2Icon,
  WrenchIcon,
  XIcon,
} from '@lucide/vue'
import { Alert, AlertAction, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Avatar, AvatarFallback } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { Bubble, BubbleContent } from '@/components/ui/bubble'
import { Button } from '@/components/ui/button'
import {
  Empty,
  EmptyDescription,
  EmptyHeader,
  EmptyMedia,
  EmptyTitle,
} from '@/components/ui/empty'
import { Field, FieldLabel } from '@/components/ui/field'
import {
  InputGroup,
  InputGroupAddon,
  InputGroupButton,
  InputGroupText,
  InputGroupTextarea,
} from '@/components/ui/input-group'
import {
  Message,
  MessageAvatar,
  MessageContent,
} from '@/components/ui/message'
import {
  MessageScroller,
  MessageScrollerButton,
  MessageScrollerContent,
  MessageScrollerItem,
  MessageScrollerProvider,
  MessageScrollerViewport,
} from '@/components/ui/message-scroller'
import { Separator } from '@/components/ui/separator'
import { Spinner } from '@/components/ui/spinner'
import { Switch } from '@/components/ui/switch'
import {
  Trace,
  TraceDescription,
  TraceIcon,
  TraceLine,
  TraceTitle,
} from '@/components/ui/trace'
import { streamAiChat } from '../api'

const props = defineProps({
  activeNote: { type: Object, default: null },
  selectedText: { type: String, default: '' },
})

const emit = defineEmits(['clear-selection', 'notes-mutated', 'auth-expired'])

const includeNoteContext = ref(true)
const inputText = ref('')
const streaming = ref(false)
const messages = ref([])
let abortController = null

function escapeHtml(text = '') {
  return String(text)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
}

function isSafeUrl(url = '') {
  const trimmed = String(url).trim()
  return /^(https?:|mailto:|#|\/)/i.test(trimmed) || !trimmed.includes(':')
}

const safeMarked = new Marked({
  breaks: true,
  renderer: {
    html({ text }) {
      return escapeHtml(text)
    },
    link({ href, title, tokens }) {
      const label = this.parser.parseInline(tokens)
      if (!isSafeUrl(href)) return label
      const titleAttr = title ? ` title="${escapeHtml(title)}"` : ''
      const external = /^https?:/i.test((href || '').trim())
        ? ' target="_blank" rel="noopener noreferrer"'
        : ''
      return `<a href="${escapeHtml((href || '').trim())}"${titleAttr}${external}>${label}</a>`
    },
    image({ href, title, text }) {
      if (!isSafeUrl(href)) return escapeHtml(text || '')
      const titleAttr = title ? ` title="${escapeHtml(title)}"` : ''
      return `<img src="${escapeHtml((href || '').trim())}" alt="${escapeHtml(text || '')}"${titleAttr} />`
    },
  },
})

function renderMarkdown(text) {
  return safeMarked.parse(text || '')
}

function stopStream() {
  if (abortController) {
    abortController.abort()
    abortController = null
  }
  streaming.value = false
}

function clearHistory() {
  if (streaming.value) return
  messages.value = []
}

async function sendPrompt({ text, mode = 'qa' }) {
  if (streaming.value) return
  const trimmed = (text || '').trim()
  if (!trimmed && mode !== 'summary') return

  const displayQuestion =
    trimmed ||
    (props.activeNote
      ? `请总结笔记《${props.activeNote.title}》并保存摘要`
      : '请总结笔记内容')

  const historySnapshot = messages.value
    .filter((m) => m.content && !m.error)
    .slice(-10)
    .map((m) => ({ role: m.role, content: m.content }))

  messages.value.push({
    id: `u-${Date.now()}`,
    role: 'user',
    content: displayQuestion,
    quote: props.selectedText || '',
  })

  const assistantId = `a-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`
  messages.value.push({
    id: assistantId,
    role: 'assistant',
    content: '',
    tools: [],
    error: false,
  })
  const targetIndex = messages.value.length - 1

  if (mode === 'qa') {
    inputText.value = ''
  }

  streaming.value = true
  abortController = new AbortController()

  let mutatedInTurn = false
  try {
    await streamAiChat(
      {
        noteId:
          includeNoteContext.value && props.activeNote?.id
            ? props.activeNote.id
            : null,
        selectedText: props.selectedText || null,
        message: displayQuestion,
        mode,
        history: historySnapshot,
      },
      {
        signal: abortController.signal,
        onToken(chunk) {
          messages.value[targetIndex].content += chunk
        },
        onTool(evt) {
          messages.value[targetIndex].tools.push({
            name: evt.toolName,
            detail: evt.detail,
          })
          if (evt.mutated) {
            mutatedInTurn = true
          }
        },
        onError(errMsg) {
          messages.value[targetIndex].error = true
          messages.value[targetIndex].content = errMsg
        },
      },
    )
  } catch (err) {
    if (err.status === 401) {
      emit('auth-expired')
      return
    }
    if (err.name !== 'AbortError') {
      messages.value[targetIndex].error = true
      messages.value[targetIndex].content = err.message || '请求失败'
    }
  } finally {
    streaming.value = false
    abortController = null
    if (mutatedInTurn) {
      emit('notes-mutated')
    }
  }
}

function handleEnter(e) {
  if (e.isComposing || e.keyCode === 229) return
  if (!e.shiftKey) {
    e.preventDefault()
    sendPrompt({ text: inputText.value, mode: 'qa' })
  }
}

function askSelectedOrNote() {
  const prompt = props.selectedText
    ? '请结合上下文，用通俗易懂的方式详细解释我选中的这段笔记内容，并举一个例子。'
    : '请帮我梳理这篇笔记里最容易考或最容易混淆的知识点。'
  sendPrompt({ text: prompt, mode: 'qa' })
}

function askMarkMastered() {
  if (!props.activeNote?.id) return
  sendPrompt({
    text: `我已经掌握笔记 #${props.activeNote.id}《${props.activeNote.title}》了，请帮我标记为已掌握并记录一次复习。`,
    mode: 'qa',
  })
}

function askPendingNotes() {
  sendPrompt({
    text: '请帮我查一下当前还有哪些待复习的笔记，并给出复习顺序建议。',
    mode: 'qa',
  })
}
</script>

<template>
  <aside class="flex h-full min-h-0 flex-col bg-muted/20">
    <!-- 顶部上下文栏 -->
    <div class="flex flex-col gap-2.5 border-b bg-background p-3.5">
      <div class="flex items-center justify-between gap-2">
        <div class="flex items-center gap-2 min-w-0">
          <BotIcon class="size-4 shrink-0 text-primary" />
          <span class="truncate text-sm font-semibold">AI 复习助手</span>
          <Badge variant="secondary">SSE + Tool</Badge>
        </div>

        <Button
          variant="ghost"
          size="xs"
          type="button"
          :disabled="streaming || messages.length === 0"
          @click="clearHistory"
        >
          <Trash2Icon data-icon="inline-start" />
          清空
        </Button>
      </div>

      <div class="flex items-center justify-between gap-2 text-xs text-muted-foreground">
        <span v-if="activeNote?.id" class="truncate">
          上下文：#{{ activeNote.id }} {{ activeNote.title }}
        </span>
        <span v-else class="truncate">未选定已保存笔记（仍可调用查询工具）</span>

        <Field orientation="horizontal" class="w-auto shrink-0 gap-1.5">
          <Switch id="ctx-switch" v-model="includeNoteContext" size="sm" />
          <FieldLabel for="ctx-switch" class="text-xs font-normal text-muted-foreground">
            携带正文
          </FieldLabel>
        </Field>
      </div>

      <Alert v-if="selectedText">
        <QuoteIcon />
        <AlertTitle class="text-xs">已引用划选片段</AlertTitle>
        <AlertDescription class="line-clamp-2 text-xs">
          {{ selectedText }}
        </AlertDescription>
        <AlertAction>
          <Button
            variant="ghost"
            size="icon-xs"
            type="button"
            aria-label="清除选中片段"
            @click="emit('clear-selection')"
          >
            <XIcon />
          </Button>
        </AlertAction>
      </Alert>
    </div>

    <!-- 消息流区域（MessageScroller + Message + Bubble + Trace） -->
    <div class="min-h-0 flex-1">
      <Empty v-if="messages.length === 0" class="h-full border-0">
        <EmptyHeader>
          <EmptyMedia variant="icon">
            <SparklesIcon />
          </EmptyMedia>
          <EmptyTitle>开始复习提问</EmptyTitle>
          <EmptyDescription>
            在中间笔记区划选片段或点击下方快捷动作，支持流式答疑、摘要回写与 Function Calling。
          </EmptyDescription>
        </EmptyHeader>
      </Empty>

      <MessageScrollerProvider v-else :auto-scroll="true">
        <MessageScroller class="h-full">
          <MessageScrollerViewport class="px-3.5 py-4">
            <MessageScrollerContent class="gap-4">
              <MessageScrollerItem
                v-for="(msg, idx) in messages"
                :key="msg.id"
                :message-id="msg.id"
                :scroll-anchor="msg.role === 'assistant'"
              >
                <Message :align="msg.role === 'user' ? 'end' : 'start'">
                  <MessageAvatar>
                    <Avatar size="sm">
                      <AvatarFallback>{{ msg.role === 'user' ? '我' : 'AI' }}</AvatarFallback>
                    </Avatar>
                  </MessageAvatar>

                  <MessageContent>
                    <!-- Function Calling 调用轨迹 -->
                    <Trace v-if="msg.tools && msg.tools.length" class="gap-1.5">
                      <TraceLine
                        v-for="(tool, tIdx) in msg.tools"
                        :key="tIdx"
                        :status="streaming && idx === messages.length - 1 && !msg.content ? 'running' : undefined"
                      >
                        <TraceIcon>
                          <WrenchIcon />
                        </TraceIcon>
                        <TraceTitle>{{ tool.name }}</TraceTitle>
                        <TraceDescription>{{ tool.detail }}</TraceDescription>
                      </TraceLine>
                    </Trace>

                    <Bubble
                      :align="msg.role === 'user' ? 'end' : 'start'"
                      :variant="msg.role === 'user' ? 'default' : msg.error ? 'destructive' : 'outline'"
                    >
                      <BubbleContent v-if="msg.role === 'user'" class="whitespace-pre-wrap">
                        <div
                          v-if="msg.quote"
                          class="mb-1.5 border-l-2 border-primary-foreground/50 pl-2 text-xs opacity-85"
                        >
                          [引用] {{ msg.quote.slice(0, 80) }}{{ msg.quote.length > 80 ? '...' : '' }}
                        </div>
                        {{ msg.content }}
                      </BubbleContent>

                      <BubbleContent v-else>
                        <div
                          v-if="msg.content"
                          class="markdown-prose text-sm"
                          v-html="renderMarkdown(msg.content)"
                        />
                        <div
                          v-else-if="streaming && idx === messages.length - 1"
                          class="flex items-center gap-2 text-muted-foreground"
                        >
                          <Spinner />
                          <span>思考中...</span>
                        </div>
                      </BubbleContent>
                    </Bubble>
                  </MessageContent>
                </Message>
              </MessageScrollerItem>
            </MessageScrollerContent>
          </MessageScrollerViewport>
          <MessageScrollerButton />
        </MessageScroller>
      </MessageScrollerProvider>
    </div>

    <Separator />

    <!-- 快捷操作与输入区 -->
    <div class="flex flex-col gap-2.5 bg-background p-3">
      <div class="flex flex-wrap gap-1.5">
        <Button
          variant="outline"
          size="xs"
          type="button"
          :disabled="streaming || !activeNote?.id"
          @click="sendPrompt({ text: '', mode: 'summary' })"
        >
          <SparklesIcon data-icon="inline-start" />
          总结并保存摘要
        </Button>

        <Button
          variant="outline"
          size="xs"
          type="button"
          :disabled="streaming || (!activeNote?.id && !selectedText)"
          @click="askSelectedOrNote"
        >
          <QuoteIcon data-icon="inline-start" />
          {{ selectedText ? '解释选中片段' : '梳理核心考点' }}
        </Button>

        <Button
          variant="outline"
          size="xs"
          type="button"
          :disabled="streaming || !activeNote?.id"
          @click="askMarkMastered"
        >
          <CheckCircle2Icon data-icon="inline-start" />
          标记已掌握
        </Button>

        <Button
          variant="outline"
          size="xs"
          type="button"
          :disabled="streaming"
          @click="askPendingNotes"
        >
          <ListTodoIcon data-icon="inline-start" />
          查待复习笔记
        </Button>
      </div>

      <InputGroup>
        <InputGroupTextarea
          v-model="inputText"
          rows="2"
          placeholder="针对笔记或选中片段提问，或输入工具指令（如：帮我存成新笔记）..."
          :disabled="streaming"
          @keydown.enter="handleEnter"
        />
        <InputGroupAddon align="block-end" class="justify-between">
          <InputGroupText class="text-xs">Enter 发送 · Shift+Enter 换行</InputGroupText>
          <InputGroupButton
            v-if="streaming"
            variant="destructive"
            size="xs"
            type="button"
            @click="stopStream"
          >
            <SquareIcon />
            停止生成
          </InputGroupButton>
          <InputGroupButton
            v-else
            variant="default"
            size="xs"
            type="button"
            :disabled="!inputText.trim()"
            @click="sendPrompt({ text: inputText, mode: 'qa' })"
          >
            <SendIcon />
            发送
          </InputGroupButton>
        </InputGroupAddon>
      </InputGroup>
    </div>
  </aside>
</template>
