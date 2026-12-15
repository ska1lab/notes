<script setup>
import 'vue-sonner/style.css'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useDebounceFn } from '@vueuse/core'
import { toast } from 'vue-sonner'
import { cn } from 'cn'
import {
  BookOpenIcon,
  CheckCircle2Icon,
  ChevronDownIcon,
  CodeIcon,
  EyeIcon,
  FileTextIcon,
  ListTreeIcon,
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
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from '@/components/ui/collapsible'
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
const globalStats = reactive({ total: 0, mastered: 0 })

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

const savedSnapshot = reactive({
  title: '',
  category: '默认分类',
  content: '',
  summary: '',
})
const hasDraft = ref(false)
const outline = ref([])
const outlineOpen = ref(true)
const markdownEditorRef = ref(null)
const sourceTextareaRef = ref(null)

const unsavedDialogOpen = ref(false)
const pendingAction = ref(null)

const viewMode = ref('rich') // rich | source
const saving = ref(false)
const pendingSelection = ref('')
const lockedSelection = ref('')

let loadSeq = 0
let outlineSeq = 0

const activeNote = computed(() => {
  const fromList = notes.value.find((n) => n.id === activeNoteId.value)
  if (fromList) return fromList
  if (!editor.id) return null
  return {
    id: editor.id,
    title: editor.title,
    category: editor.category,
    content: editor.content,
    summary: editor.summary,
    mastered: editor.mastered,
    reviewCount: editor.reviewCount,
  }
})
const hasActiveFilter = computed(() =>
  Boolean(
    filters.keyword.trim() ||
    (filters.category && filters.category !== ALL_CATEGORY) ||
    filters.mastered !== 'all',
  ),
)
const isDirty = computed(() =>
  Boolean(
    (editor.id || hasDraft.value) &&
    (editor.title !== savedSnapshot.title ||
      editor.category !== savedSnapshot.category ||
      editor.content !== savedSnapshot.content ||
      editor.summary !== savedSnapshot.summary),
  ),
)

function updateSavedSnapshot(source) {
  savedSnapshot.title = source.title || ''
  savedSnapshot.category = source.category || '默认分类'
  savedSnapshot.content = source.content || ''
  savedSnapshot.summary = source.summary || ''
}

function syncEditor(note) {
  hasDraft.value = false
  if (!note) {
    editor.id = null
    editor.title = ''
    editor.category = '默认分类'
    editor.content = ''
    editor.summary = ''
    editor.mastered = false
    editor.reviewCount = 0
    updateSavedSnapshot(editor)
    return
  }
  editor.id = note.id
  editor.title = note.title || ''
  editor.category = note.category || '默认分类'
  editor.content = note.content || ''
  editor.summary = note.summary || ''
  editor.mastered = Boolean(note.mastered)
  editor.reviewCount = note.reviewCount || 0
  updateSavedSnapshot(editor)
}

async function loadOutline(noteId) {
  const seq = ++outlineSeq
  if (!noteId) {
    outline.value = []
    return
  }
  try {
    const items = await apiRequest(`/api/notes/${noteId}/outline`)
    if (seq !== outlineSeq || activeNoteId.value !== noteId) return
    outline.value = Array.isArray(items) ? items : []
  } catch (err) {
    if (err.status === 401) {
      handleAuthExpired()
    } else if (seq === outlineSeq) {
      outline.value = []
    }
  }
}

async function loadMetaAndNotes(
  preserveSelection = true,
  { preserveDirtyEditor = false, refreshStats = false } = {},
) {
  const seq = ++loadSeq
  const params = new URLSearchParams()
  if (filters.category && filters.category !== ALL_CATEGORY) {
    params.set('category', filters.category)
  }
  if (filters.mastered === 'pending') params.set('mastered', 'false')
  if (filters.mastered === 'mastered') params.set('mastered', 'true')
  if (filters.keyword.trim()) params.set('keyword', filters.keyword.trim())

  const query = params.toString() ? `?${params.toString()}` : ''
  const shouldFetchAllForStats = hasActiveFilter.value && refreshStats

  const requests = [
    apiRequest(`/api/notes${query}`),
    apiRequest('/api/notes/categories'),
  ]
  if (shouldFetchAllForStats) {
    requests.push(apiRequest('/api/notes'))
  }

  const [noteList, categoryList, allNotesList] = await Promise.all(requests)
  if (seq !== loadSeq) return

  notes.value = noteList
  categories.value = categoryList

  if (!hasActiveFilter.value) {
    globalStats.total = noteList.length
    globalStats.mastered = noteList.filter((n) => n.mastered).length
  } else if (allNotesList) {
    globalStats.total = allNotesList.length
    globalStats.mastered = allNotesList.filter((n) => n.mastered).length
  }

  if (preserveDirtyEditor && isDirty.value && (editor.id || hasDraft.value)) {
    const matched = editor.id ? noteList.find((n) => n.id === editor.id) : null
    if (matched) {
      editor.mastered = Boolean(matched.mastered)
      editor.reviewCount = matched.reviewCount || 0
      if (editor.summary === savedSnapshot.summary) {
        editor.summary = matched.summary || ''
        savedSnapshot.summary = editor.summary
      }
      await loadOutline(matched.id)
    }
    return
  }

  if (preserveSelection && activeNoteId.value) {
    const matched = noteList.find((n) => n.id === activeNoteId.value)
    if (matched) {
      syncEditor(matched)
      await loadOutline(matched.id)
      return
    }
  }

  if (noteList.length > 0) {
    activeNoteId.value = noteList[0].id
    syncEditor(noteList[0])
    await loadOutline(noteList[0].id)
  } else {
    activeNoteId.value = null
    syncEditor(null)
    outline.value = []
  }
}

const debouncedSearch = useDebounceFn(() => {
  loadMetaAndNotes(true, { preserveDirtyEditor: true }).catch((err) => {
    if (err.status === 401) handleAuthExpired()
    else toast.error(err.message || '检索失败')
  })
}, 280)

async function onAuthenticated(user) {
  currentUser.value = user
  try {
    const aiInfo = await apiRequest('/api/ai/info')
    if (aiInfo?.model) modelName.value = aiInfo.model
  } catch {
    // 使用默认模型标识
  }
  await loadMetaAndNotes(false, { refreshStats: true })
}

function resetWorkspaceState() {
  notes.value = []
  categories.value = []
  activeNoteId.value = null
  globalStats.total = 0
  globalStats.mastered = 0
  outline.value = []
  unsavedDialogOpen.value = false
  pendingAction.value = null
  pendingSelection.value = ''
  lockedSelection.value = ''
  syncEditor(null)
}

function handleAuthExpired() {
  setToken('')
  currentUser.value = null
  resetWorkspaceState()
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
  resetWorkspaceState()
  toast.success('已退出登录')
}

function runWithUnsavedGuard(action) {
  if (isDirty.value) {
    pendingAction.value = action
    unsavedDialogOpen.value = true
    return
  }
  action()
}

function doSelectNote(note) {
  activeNoteId.value = note.id
  syncEditor(note)
  pendingSelection.value = ''
  lockedSelection.value = ''
  loadOutline(note.id)
}

function selectNote(note) {
  if (note.id === activeNoteId.value && !hasDraft.value) {
    return
  }
  runWithUnsavedGuard(() => doSelectNote(note))
}

function doStartNewNote() {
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
  hasDraft.value = true
  outline.value = []
  viewMode.value = 'rich'
  pendingSelection.value = ''
  lockedSelection.value = ''
}

function startNewNote() {
  runWithUnsavedGuard(doStartNewNote)
}

function confirmDiscardAndSwitch() {
  unsavedDialogOpen.value = false
  const action = pendingAction.value
  pendingAction.value = null
  action?.()
}

async function confirmSaveAndSwitch() {
  const ok = await saveNote()
  if (!ok) return
  unsavedDialogOpen.value = false
  const action = pendingAction.value
  pendingAction.value = null
  action?.()
}

async function saveNote() {
  if (!editor.title.trim() || !editor.content.trim()) {
    toast.error('笔记标题和正文不能为空')
    return false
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
    syncEditor(saved)
    await loadMetaAndNotes(true, { refreshStats: true })
    return true
  } catch (err) {
    if (err.status === 401) handleAuthExpired()
    else toast.error(err.message)
    return false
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
    editor.mastered = Boolean(updated.mastered)
    editor.reviewCount = updated.reviewCount || 0
    toast.success(updated.mastered ? '已标记为已掌握并记录复习' : '已设为待复习')
    await loadMetaAndNotes(true, { preserveDirtyEditor: true, refreshStats: true })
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
    syncEditor(null)
    outline.value = []
    toast.success('笔记已删除')
    await loadMetaAndNotes(false, { refreshStats: true })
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
    loadMetaAndNotes(true, { preserveDirtyEditor: true })
  }
}

function handleViewModeChange(value) {
  if (value) {
    viewMode.value = value
    pendingSelection.value = ''
  }
}

function jumpToOutline(item, index) {
  if (viewMode.value === 'rich') {
    markdownEditorRef.value?.scrollToHeading(item, index)
    return
  }

  const textarea = sourceTextareaRef.value?.$el
  if (!textarea) return

  const lines = (editor.content || '').split(/\r?\n/)
  let inCodeBlock = false
  let headingIdx = -1
  let charOffset = 0
  let targetLine = -1
  let targetStart = 0
  let targetEnd = 0

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i]
    const trimmed = line.trim()
    if (trimmed.startsWith('```')) {
      inCodeBlock = !inCodeBlock
    } else if (!inCodeBlock && /^#{1,6}\s+.+/.test(trimmed)) {
      headingIdx++
      if (headingIdx === index) {
        targetLine = i
        targetStart = charOffset
        targetEnd = charOffset + line.length
        break
      }
    }
    charOffset += line.length + 1
  }

  if (targetLine < 0) return

  textarea.focus()
  textarea.setSelectionRange(targetStart, targetEnd)
  const viewport = textarea.closest('[data-slot="scroll-area-viewport"]')
  if (viewport && lines.length > 0) {
    const ratio = targetLine / lines.length
    viewport.scrollTo({
      top: Math.max(0, ratio * viewport.scrollHeight - 40),
      behavior: 'smooth',
    })
  }
}

function handleBeforeUnload(e) {
  if (isDirty.value) {
    e.preventDefault()
    e.returnValue = ''
  }
}

onMounted(async () => {
  window.addEventListener('beforeunload', handleBeforeUnload)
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

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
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
          <Badge variant="secondary">共 {{ globalStats.total }} 篇</Badge>
          <Badge variant="outline">已掌握 {{ globalStats.mastered }} 篇</Badge>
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
                    @input="debouncedSearch"
                  />
                </InputGroup>

                <Select
                  :model-value="filters.category"
                  @update:model-value="(val) => { filters.category = val; loadMetaAndNotes(true, { preserveDirtyEditor: true }) }"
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
                  <div
                    v-if="hasActiveFilter"
                    class="px-1 text-xs text-muted-foreground"
                  >
                    当前筛选命中 {{ notes.length }} 篇
                  </div>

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
              <Empty v-if="!editor.id && !hasDraft" class="h-full border-0">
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

                  <Badge v-if="isDirty" variant="secondary" class="text-xs">
                    未保存
                  </Badge>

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

                <!-- 章节大纲（接通 GET /api/notes/{id}/outline） -->
                <div v-if="editor.id" class="border-b bg-muted/15 px-4 py-2">
                  <Collapsible v-model:open="outlineOpen">
                    <div class="flex items-center justify-between gap-2">
                      <CollapsibleTrigger as-child>
                        <Button variant="ghost" size="xs" type="button" class="gap-1.5 px-1.5">
                          <ListTreeIcon class="size-3.5 text-primary" />
                          <span>章节大纲 ({{ outline.length }})</span>
                          <ChevronDownIcon
                            :class="cn('size-3.5 transition-transform', outlineOpen ? 'rotate-180' : '')"
                          />
                        </Button>
                      </CollapsibleTrigger>
                      <span v-if="isDirty" class="text-xs text-muted-foreground">
                        内容已修改，保存后同步大纲
                      </span>
                    </div>

                    <CollapsibleContent>
                      <div
                        v-if="outline.length > 0"
                        class="mt-1.5 flex max-h-28 flex-wrap gap-1.5 overflow-y-auto pt-0.5"
                      >
                        <Button
                          v-for="(item, idx) in outline"
                          :key="`${item.anchor}-${idx}`"
                          variant="outline"
                          size="xs"
                          type="button"
                          class="max-w-full font-normal"
                          @click="jumpToOutline(item, idx)"
                        >
                          <span class="font-mono text-[11px] text-muted-foreground">
                            H{{ item.level }}
                          </span>
                          <span class="truncate">{{ item.title }}</span>
                        </Button>
                      </div>
                      <p v-else class="mt-1 text-xs text-muted-foreground">
                        当前笔记暂无 Markdown 标题（使用 # / ## 可生成章节大纲）
                      </p>
                    </CollapsibleContent>
                  </Collapsible>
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
                  ref="markdownEditorRef"
                  v-model="editor.content"
                  @ask-ai="handleAskAiFromEditor"
                />

                <ScrollArea v-else class="min-h-0 flex-1 overflow-hidden">
                  <div class="p-5">
                    <Textarea
                      ref="sourceTextareaRef"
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
              @notes-mutated="loadMetaAndNotes(true, { preserveDirtyEditor: true, refreshStats: true })"
              @auth-expired="handleAuthExpired"
            />
          </ResizablePanel>
        </ResizablePanelGroup>
      </div>
    </div>

    <AlertDialog
      :open="unsavedDialogOpen"
      @update:open="(open) => { unsavedDialogOpen = open; if (!open) pendingAction = null }"
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>当前笔记有未保存修改</AlertDialogTitle>
          <AlertDialogDescription>
            切换笔记或新建草稿前，是否先保存当前对《{{ editor.title || '未命名笔记' }}》的修改？
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel @click="pendingAction = null">继续编辑</AlertDialogCancel>
          <Button variant="outline" type="button" :disabled="saving" @click="confirmDiscardAndSwitch">
            丢弃修改
          </Button>
          <Button type="button" :disabled="saving" @click="confirmSaveAndSwitch">
            <Spinner v-if="saving" data-icon="inline-start" />
            {{ saving ? '保存中...' : '保存并切换' }}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>

    <Toaster />
  </TooltipProvider>
</template>
