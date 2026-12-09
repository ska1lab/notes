<script setup>
import 'vue-sonner/style.css'
import { computed, onMounted, reactive, ref } from 'vue'
import { toast } from 'vue-sonner'
import { cn } from 'cn'
import {
  BookOpenIcon,
  CheckCircle2Icon,
  CodeIcon,
  EyeIcon,
  FileTextIcon,
  LogOutIcon,
  PlusIcon,
  QuoteIcon,
  RotateCcwIcon,
  SaveIcon,
  SearchIcon,
  SparklesIcon,
  Trash2Icon,
} from '@lucide/vue'
import { Alert, AlertAction, AlertDescription, AlertTitle } from '@/components/ui/alert'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/components/ui/alert-dialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import {
  Empty,
  EmptyContent,
  EmptyDescription,
  EmptyHeader,
  EmptyMedia,
  EmptyTitle,
} from '@/components/ui/empty'
import { Input } from '@/components/ui/input'
import {
  InputGroup,
  InputGroupAddon,
  InputGroupInput,
} from '@/components/ui/input-group'
import {
  ResizableHandle,
  ResizablePanel,
  ResizablePanelGroup,
} from '@/components/ui/resizable'
import { ScrollArea } from '@/components/ui/scroll-area'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Separator } from '@/components/ui/separator'
import { Toaster } from '@/components/ui/sonner'
import { Spinner } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group'
import {
  Tooltip,
  TooltipContent,
  TooltipProvider,
  TooltipTrigger,
} from '@/components/ui/tooltip'
import { apiRequest, getToken, setToken } from './api'
import AuthView from './components/AuthView.vue'
import AiChatPanel from './components/AiChatPanel.vue'
import MarkdownEditor from './components/MarkdownEditor.vue'

const ALL_CATEGORY = '__all__'

const currentUser = ref(null)
const checkingAuth = ref(true)
const modelName = ref('auto/gpt-6-luna')

const notes = ref([])
const categories = ref([])
const activeNoteId = ref(null)

const filters = reactive({
  keyword: '',
  category: ALL_CATEGORY,
  mastered: 'all', // all | pending | mastered
})

const editor = reactive({
  id: null,
  title: '',
  category: '默认分类',
  content: '',
  summary: '',
  mastered: false,
  reviewCount: 0,
})

const viewMode = ref('rich') // rich | source
const saving = ref(false)
const pendingSelection = ref('')
const lockedSelection = ref('')

const activeNote = computed(() => notes.value.find((n) => n.id === activeNoteId.value) || null)
const masteredTotal = computed(() => notes.value.filter((n) => n.mastered).length)

function syncEditor(note) {
  if (!note) {
    editor.id = null
    editor.title = ''
    editor.category = '默认分类'
    editor.content = ''
    editor.summary = ''
    editor.mastered = false
    editor.reviewCount = 0
    return
  }
  editor.id = note.id
  editor.title = note.title || ''
  editor.category = note.category || '默认分类'
  editor.content = note.content || ''
  editor.summary = note.summary || ''
  editor.mastered = Boolean(note.mastered)
  editor.reviewCount = note.reviewCount || 0
}

async function loadMetaAndNotes(preserveSelection = true) {
  const params = new URLSearchParams()
  if (filters.category && filters.category !== ALL_CATEGORY) {
    params.set('category', filters.category)
  }
  if (filters.mastered === 'pending') params.set('mastered', 'false')
  if (filters.mastered === 'mastered') params.set('mastered', 'true')
  if (filters.keyword.trim()) params.set('keyword', filters.keyword.trim())

  const query = params.toString() ? `?${params.toString()}` : ''
  const [noteList, categoryList] = await Promise.all([
    apiRequest(`/api/notes${query}`),
    apiRequest('/api/notes/categories'),
  ])

  notes.value = noteList
  categories.value = categoryList

  if (preserveSelection && activeNoteId.value) {
    const matched = noteList.find((n) => n.id === activeNoteId.value)
    if (matched) {
      syncEditor(matched)
      return
    }
  }

  if (noteList.length > 0) {
    activeNoteId.value = noteList[0].id
    syncEditor(noteList[0])
  } else {
    activeNoteId.value = null
    syncEditor(null)
  }
}

async function onAuthenticated(user) {
  currentUser.value = user
  try {
    const aiInfo = await apiRequest('/api/ai/info')
    if (aiInfo?.model) modelName.value = aiInfo.model
  } catch {
    // 使用默认模型标识
  }
  await loadMetaAndNotes(false)
}

function handleAuthExpired() {
  setToken('')
  currentUser.value = null
  notes.value = []
  activeNoteId.value = null
  syncEditor(null)
  toast.error('登录状态已过期，请重新登录')
}

async function logout() {
  try {
    await apiRequest('/api/auth/logout', { method: 'POST' })
  } catch {
    // 忽略退出时异常
  }
  setToken('')
  currentUser.value = null
  notes.value = []
  activeNoteId.value = null
  syncEditor(null)
  toast.success('已退出登录')
}

function selectNote(note) {
  activeNoteId.value = note.id
  syncEditor(note)
  pendingSelection.value = ''
  lockedSelection.value = ''
}

function startNewNote() {
  activeNoteId.value = null
  syncEditor({
    id: null,
    title: '未命名复习笔记',
    category: filters.category !== ALL_CATEGORY ? filters.category : '默认分类',
    content: '## 核心知识点\n\n在这里直接输入 Markdown（如 `# 标题`、`- 列表`、`**加粗**`），选中任意片段即可通过浮动气泡「问 AI」。',
    summary: '',
    mastered: false,
    reviewCount: 0,
  })
  viewMode.value = 'rich'
  pendingSelection.value = ''
  lockedSelection.value = ''
}

async function saveNote() {
  if (!editor.title.trim() || !editor.content.trim()) {
    toast.error('笔记标题和正文不能为空')
    return
  }

  saving.value = true
  try {
    const body = JSON.stringify({
      title: editor.title.trim(),
      category: editor.category.trim() || '默认分类',
      content: editor.content,
      summary: editor.summary,
      mastered: editor.mastered,
    })

    let saved
    if (editor.id) {
      saved = await apiRequest(`/api/notes/${editor.id}`, { method: 'PUT', body })
      toast.success('笔记已保存')
    } else {
      saved = await apiRequest('/api/notes', { method: 'POST', body })
      toast.success('新笔记已创建')
    }

    activeNoteId.value = saved.id
    await loadMetaAndNotes(true)
  } catch (err) {
    if (err.status === 401) handleAuthExpired()
    else toast.error(err.message)
  } finally {
    saving.value = false
  }
}

async function toggleReview() {
  if (!editor.id) return
  try {
    const updated = await apiRequest(
      `/api/notes/${editor.id}/review?mastered=${!editor.mastered}`,
      { method: 'PATCH' },
    )
    toast.success(updated.mastered ? '已标记为已掌握并记录复习' : '已设为待复习')
    await loadMetaAndNotes(true)
  } catch (err) {
    if (err.status === 401) handleAuthExpired()
    else toast.error(err.message)
  }
}

async function deleteNote() {
  if (!editor.id) return
  try {
    await apiRequest(`/api/notes/${editor.id}`, { method: 'DELETE' })
    activeNoteId.value = null
    toast.success('笔记已删除')
    await loadMetaAndNotes(false)
  } catch (err) {
    if (err.status === 401) handleAuthExpired()
    else toast.error(err.message)
  }
}

function captureEditorSelection(event) {
  const el = event.target
  const text = el.value.slice(el.selectionStart, el.selectionEnd).trim()
  if (text) {
    pendingSelection.value = text
  }
}

function sendSelectionToChat() {
  if (!pendingSelection.value) return
  lockedSelection.value = pendingSelection.value
  pendingSelection.value = ''
}

function handleAskAiFromEditor(text) {
  lockedSelection.value = text
  pendingSelection.value = ''
  toast.success('已引用选中片段到右侧 AI 提问')
}

function handleMasteredFilterChange(value) {
  if (value) {
    filters.mastered = value
    loadMetaAndNotes(true)
  }
}

function handleViewModeChange(value) {
  if (value) {
    viewMode.value = value
    pendingSelection.value = ''
  }
}

onMounted(async () => {
  if (!getToken()) {
    checkingAuth.value = false
    return
  }
  try {
    const user = await apiRequest('/api/auth/me')
    await onAuthenticated(user)
  } catch {
    setToken('')
  } finally {
    checkingAuth.value = false
  }
})
</script>

<template>
  <TooltipProvider>
    <div v-if="checkingAuth" class="flex h-screen items-center justify-center gap-2 text-muted-foreground">
      <Spinner />
      <span>正在验证登录状态...</span>
    </div>

    <AuthView v-else-if="!currentUser" @authenticated="onAuthenticated" />

    <div v-else class="flex h-screen flex-col overflow-hidden bg-background">
      <!-- 顶部导航栏 -->
      <header class="flex h-13 shrink-0 items-center justify-between gap-3 border-b px-4">
        <div class="flex items-center gap-3 min-w-0">
          <div class="flex items-center gap-2 font-semibold">
            <BookOpenIcon class="size-4 text-primary" />
            <span class="truncate">知拾 · 笔记复习助手</span>
          </div>
          <Badge variant="secondary">共 {{ notes.length }} 篇</Badge>
          <Badge variant="outline">已掌握 {{ masteredTotal }} 篇</Badge>
        </div>

        <div class="flex items-center gap-2.5 shrink-0">
          <Badge variant="secondary" class="font-mono">{{ modelName }}</Badge>
          <Separator orientation="vertical" class="h-4" />
          <span class="text-sm text-muted-foreground">
            {{ currentUser.nickname }} (@{{ currentUser.username }})
          </span>
          <Button variant="outline" size="sm" type="button" @click="logout">
            <LogOutIcon data-icon="inline-start" />
            退出登录
          </Button>
        </div>
      </header>

      <!-- 主工作区（三栏可拖拽调宽） -->
      <div class="min-h-0 flex-1">
        <ResizablePanelGroup direction="horizontal" class="h-full">
          <!-- 左侧：笔记列表与筛选 -->
          <ResizablePanel :default-size="22" :min-size="16" :max-size="34">
            <aside class="flex h-full min-h-0 flex-col bg-muted/20">
              <div class="flex flex-col gap-2.5 border-b p-3">
                <Button class="w-full" type="button" @click="startNewNote">
                  <PlusIcon data-icon="inline-start" />
                  新建笔记
                </Button>

                <InputGroup>
                  <InputGroupAddon>
                    <SearchIcon />
                  </InputGroupAddon>
                  <InputGroupInput
                    v-model="filters.keyword"
                    placeholder="搜索标题或正文..."
                    @input="loadMetaAndNotes(true)"
                  />
                </InputGroup>

                <Select
                  :model-value="filters.category"
                  @update:model-value="(val) => { filters.category = val; loadMetaAndNotes(true) }"
                >
                  <SelectTrigger class="w-full">
                    <SelectValue placeholder="全部分类" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectGroup>
                      <SelectItem :value="ALL_CATEGORY">全部分类</SelectItem>
                      <SelectItem v-for="cat in categories" :key="cat" :value="cat">
                        {{ cat }}
                      </SelectItem>
                    </SelectGroup>
                  </SelectContent>
                </Select>

                <ToggleGroup
                  :model-value="filters.mastered"
                  type="single"
                  variant="outline"
                  size="sm"
                  class="w-full"
                  @update:model-value="handleMasteredFilterChange"
                >
                  <ToggleGroupItem value="all" class="flex-1">全部</ToggleGroupItem>
                  <ToggleGroupItem value="pending" class="flex-1">待复习</ToggleGroupItem>
                  <ToggleGroupItem value="mastered" class="flex-1">已掌握</ToggleGroupItem>
                </ToggleGroup>
              </div>

              <ScrollArea class="min-h-0 flex-1 overflow-hidden">
                <div class="flex flex-col gap-2 p-2.5">
                  <Empty v-if="notes.length === 0" class="border border-dashed">
                    <EmptyHeader>
                      <EmptyMedia variant="icon">
                        <FileTextIcon />
                      </EmptyMedia>
                      <EmptyTitle>暂无匹配笔记</EmptyTitle>
                      <EmptyDescription>尝试切换筛选条件，或新建一篇复习笔记。</EmptyDescription>
                    </EmptyHeader>
                    <EmptyContent>
                      <Button size="sm" type="button" @click="startNewNote">
                        <PlusIcon data-icon="inline-start" />
                        新建笔记
                      </Button>
                    </EmptyContent>
                  </Empty>

                  <button
                    v-for="note in notes"
                    :key="note.id"
                    type="button"
                    :class="cn(
                      'flex w-full flex-col gap-2 rounded-lg border bg-card p-3 text-left transition-colors hover:bg-accent/50',
                      note.id === activeNoteId ? 'border-primary bg-accent/60' : 'border-border',
                    )"
                    @click="selectNote(note)"
                  >
                    <div class="truncate text-sm font-medium">{{ note.title }}</div>
                    <div class="flex items-center justify-between gap-2">
                      <Badge variant="outline">{{ note.category }}</Badge>
                      <Badge :variant="note.mastered ? 'default' : 'secondary'">
                        {{ note.mastered ? '已掌握' : '待复习' }} · {{ note.reviewCount || 0 }}次
                      </Badge>
                    </div>
                  </button>
                </div>
              </ScrollArea>
            </aside>
          </ResizablePanel>

          <ResizableHandle with-handle />

          <!-- 中间：笔记阅读划词与编辑区 -->
          <ResizablePanel :default-size="45" :min-size="30">
            <main class="flex h-full min-h-0 flex-col bg-background">
              <Empty v-if="!editor.id && !editor.title" class="h-full border-0">
                <EmptyHeader>
                  <EmptyMedia variant="icon">
                    <BookOpenIcon />
                  </EmptyMedia>
                  <EmptyTitle>未选定笔记</EmptyTitle>
                  <EmptyDescription>从左侧选择一篇笔记阅读，或点击新建笔记开始记录。</EmptyDescription>
                </EmptyHeader>
                <EmptyContent>
                  <Button type="button" @click="startNewNote">
                    <PlusIcon data-icon="inline-start" />
                    新建笔记
                  </Button>
                </EmptyContent>
              </Empty>

              <template v-else>
                <!-- 笔记工具栏 -->
                <div class="flex flex-wrap items-center gap-2 border-b px-4 py-2.5">
                  <Input
                    v-model="editor.title"
                    placeholder="笔记标题"
                    class="min-w-44 flex-1 font-medium"
                  />
                  <Input
                    v-model="editor.category"
                    placeholder="分类"
                    class="w-28"
                  />

                  <ToggleGroup
                    :model-value="viewMode"
                    type="single"
                    variant="outline"
                    size="sm"
                    @update:model-value="handleViewModeChange"
                  >
                    <ToggleGroupItem value="rich">
                      <EyeIcon />
                      所见即所得
                    </ToggleGroupItem>
                    <ToggleGroupItem value="source">
                      <CodeIcon />
                      源码
                    </ToggleGroupItem>
                  </ToggleGroup>

                  <Button size="sm" type="button" :disabled="saving" @click="saveNote">
                    <Spinner v-if="saving" data-icon="inline-start" />
                    <SaveIcon v-else data-icon="inline-start" />
                    {{ saving ? '保存中...' : '保存' }}
                  </Button>

                  <Tooltip v-if="editor.id">
                    <TooltipTrigger as-child>
                      <Button variant="outline" size="sm" type="button" @click="toggleReview">
                        <RotateCcwIcon v-if="editor.mastered" data-icon="inline-start" />
                        <CheckCircle2Icon v-else data-icon="inline-start" />
                        {{ editor.mastered ? '设为待复习' : '标记已掌握' }}
                      </Button>
                    </TooltipTrigger>
                    <TooltipContent>点击可记录一次复习打卡并切换掌握状态</TooltipContent>
                  </Tooltip>

                  <AlertDialog v-if="editor.id">
                    <AlertDialogTrigger as-child>
                      <Button variant="destructive" size="sm" type="button">
                        <Trash2Icon data-icon="inline-start" />
                        删除
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>确认删除笔记？</AlertDialogTitle>
                        <AlertDialogDescription>
                          即将删除笔记《{{ editor.title }}》，删除后无法恢复。
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>取消</AlertDialogCancel>
                        <AlertDialogAction @click="deleteNote">确认删除</AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
                </div>

                <!-- 划词提示条 -->
                <div v-if="pendingSelection" class="border-b bg-muted/40 px-4 py-2.5">
                  <Alert>
                    <QuoteIcon />
                    <AlertTitle>已划选 {{ pendingSelection.length }} 字片段</AlertTitle>
                    <AlertDescription class="truncate">
                      {{ pendingSelection }}
                    </AlertDescription>
                    <AlertAction class="flex gap-1.5">
                      <Button size="xs" type="button" @click="sendSelectionToChat">
                        引用到 AI 提问
                      </Button>
                      <Button variant="outline" size="xs" type="button" @click="pendingSelection = ''">
                        取消
                      </Button>
                    </AlertAction>
                  </Alert>
                </div>

                <!-- AI 摘要卡片 -->
                <div v-if="editor.summary" class="px-4 pt-3">
                  <Card size="sm">
                    <CardHeader>
                      <CardTitle class="flex items-center gap-1.5 text-xs text-muted-foreground">
                        <SparklesIcon class="size-3.5" />
                        AI 复习摘要
                      </CardTitle>
                    </CardHeader>
                    <CardContent class="text-sm whitespace-pre-wrap">
                      {{ editor.summary }}
                    </CardContent>
                  </Card>
                </div>

                <!-- 笔记正文区 -->
                <MarkdownEditor
                  v-if="viewMode === 'rich'"
                  v-model="editor.content"
                  @ask-ai="handleAskAiFromEditor"
                />

                <ScrollArea v-else class="min-h-0 flex-1 overflow-hidden">
                  <div class="p-5">
                    <Textarea
                      v-model="editor.content"
                      class="min-h-110 font-mono text-sm leading-relaxed"
                      placeholder="支持 Markdown 格式编写笔记内容..."
                      @mouseup="captureEditorSelection"
                      @keyup="captureEditorSelection"
                    />
                  </div>
                </ScrollArea>

                <Separator />
                <div class="flex items-center justify-between px-4 py-2 text-xs text-muted-foreground">
                  <span>在正文划选文字会弹出浮动气泡，点「问 AI」即可定向答疑</span>
                  <span v-if="editor.id">笔记 #{{ editor.id }} · 复习 {{ editor.reviewCount }} 次</span>
                </div>
              </template>
            </main>
          </ResizablePanel>

          <ResizableHandle with-handle />

          <!-- 右侧：AI 流式答疑与 Tool Calling 聊天框 -->
          <ResizablePanel :default-size="33" :min-size="24" :max-size="48">
            <AiChatPanel
              :active-note="activeNote"
              :selected-text="lockedSelection"
              @clear-selection="lockedSelection = ''"
              @notes-mutated="loadMetaAndNotes(true)"
              @auth-expired="handleAuthExpired"
            />
          </ResizablePanel>
        </ResizablePanelGroup>
      </div>
    </div>

    <Toaster />
  </TooltipProvider>
</template>
