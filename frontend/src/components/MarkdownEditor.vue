<script setup>
import { onBeforeUnmount, watch } from 'vue'
import { Markdown } from '@tiptap/markdown'
import StarterKit from '@tiptap/starter-kit'
import { EditorContent, useEditor } from '@tiptap/vue-3'
import { BubbleMenu } from '@tiptap/vue-3/menus'
import {
  BoldIcon,
  CodeIcon,
  Heading1Icon,
  Heading2Icon,
  Heading3Icon,
  ItalicIcon,
  ListIcon,
  ListOrderedIcon,
  Redo2Icon,
  SparklesIcon,
  SquareCodeIcon,
  StrikethroughIcon,
  TextQuoteIcon,
  Undo2Icon,
} from '@lucide/vue'
import { Button } from '@/components/ui/button'
import { ScrollArea } from '@/components/ui/scroll-area'
import { Separator } from '@/components/ui/separator'

const props = defineProps({
  modelValue: { type: String, default: '' },
})

const emit = defineEmits(['update:modelValue', 'ask-ai'])

let lastEmittedMarkdown = props.modelValue || ''

const editor = useEditor({
  content: props.modelValue || '',
  contentType: 'markdown',
  extensions: [StarterKit, Markdown],
  editorProps: {
    attributes: {
      class: 'markdown-prose max-w-3xl text-sm outline-none',
    },
  },
  onUpdate({ editor: ed }) {
    const md = ed.getMarkdown()
    lastEmittedMarkdown = md
    emit('update:modelValue', md)
  },
})

watch(
  () => props.modelValue,
  (nextVal) => {
    const ed = editor.value
    const normalized = nextVal || ''
    if (!ed || normalized === lastEmittedMarkdown) return
    lastEmittedMarkdown = normalized
    ed.commands.setContent(normalized, { contentType: 'markdown', emitUpdate: false })
  },
)

function shouldShowBubble({ state }) {
  return !state.selection.empty
}

function getSelectedText() {
  const ed = editor.value
  if (!ed) return ''
  const { from, to } = ed.state.selection
  return ed.state.doc.textBetween(from, to, '\n').trim()
}

function askAiFromSelection() {
  const text = getSelectedText()
  if (text) {
    emit('ask-ai', text)
  }
}

function stripMarkdownSyntax(text) {
  return (text || '')
    .replaceAll(/!\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replaceAll(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replaceAll(/`([^`]+)`/g, '$1')
    .replaceAll(/(\*\*|__|~~)(.*?)\1/g, '$2')
    .replaceAll(/(\*|_)(.*?)\1/g, '$2')
    .trim()
}

function scrollToHeading(item, index) {
  const ed = editor.value
  if (!ed) return
  const headings = Array.from(ed.view.dom.querySelectorAll('h1, h2, h3, h4, h5, h6'))
  if (headings.length === 0) return

  const normalizedTitle = stripMarkdownSyntax(item?.title)
  let target = headings[index]
  if (
    !target ||
    Number(target.tagName.slice(1)) !== item?.level ||
    (normalizedTitle && target.textContent?.trim() !== normalizedTitle)
  ) {
    target =
      headings.find(
        (el) =>
          Number(el.tagName.slice(1)) === item?.level &&
          el.textContent?.trim() === normalizedTitle,
      ) ||
      headings.find((el) => el.textContent?.trim() === normalizedTitle) ||
      headings[index]
  }
  if (!target) return

  target.scrollIntoView({ behavior: 'smooth', block: 'start' })
  try {
    const pos = ed.view.posAtDOM(target, 0)
    ed.chain().focus().setTextSelection(pos).run()
  } catch {
    // 忽略光标定位异常，保留平滑滚动效果
  }
}

defineExpose({ scrollToHeading })

onBeforeUnmount(() => {
  editor.value?.destroy()
})
</script>

<template>
  <div v-if="editor" class="flex min-h-0 flex-1 flex-col">
    <!-- 顶部固定格式工具栏 -->
    <div class="flex flex-wrap items-center gap-0.5 border-b bg-muted/20 px-4 py-1.5">
      <Button
        size="icon-xs"
        type="button"
        title="一级标题"
        :variant="editor.isActive('heading', { level: 1 }) ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleHeading({ level: 1 }).run()"
      >
        <Heading1Icon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="二级标题"
        :variant="editor.isActive('heading', { level: 2 }) ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleHeading({ level: 2 }).run()"
      >
        <Heading2Icon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="三级标题"
        :variant="editor.isActive('heading', { level: 3 }) ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleHeading({ level: 3 }).run()"
      >
        <Heading3Icon />
      </Button>

      <Separator orientation="vertical" class="mx-1 h-4" />

      <Button
        size="icon-xs"
        type="button"
        title="加粗"
        :variant="editor.isActive('bold') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleBold().run()"
      >
        <BoldIcon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="斜体"
        :variant="editor.isActive('italic') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleItalic().run()"
      >
        <ItalicIcon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="删除线"
        :variant="editor.isActive('strike') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleStrike().run()"
      >
        <StrikethroughIcon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="行内代码"
        :variant="editor.isActive('code') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleCode().run()"
      >
        <CodeIcon />
      </Button>

      <Separator orientation="vertical" class="mx-1 h-4" />

      <Button
        size="icon-xs"
        type="button"
        title="无序列表"
        :variant="editor.isActive('bulletList') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleBulletList().run()"
      >
        <ListIcon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="有序列表"
        :variant="editor.isActive('orderedList') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleOrderedList().run()"
      >
        <ListOrderedIcon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="引用块"
        :variant="editor.isActive('blockquote') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleBlockquote().run()"
      >
        <TextQuoteIcon />
      </Button>
      <Button
        size="icon-xs"
        type="button"
        title="代码块"
        :variant="editor.isActive('codeBlock') ? 'secondary' : 'ghost'"
        @click="editor.chain().focus().toggleCodeBlock().run()"
      >
        <SquareCodeIcon />
      </Button>

      <Separator orientation="vertical" class="mx-1 h-4" />

      <Button
        size="icon-xs"
        variant="ghost"
        type="button"
        title="撤销"
        :disabled="!editor.can().undo()"
        @click="editor.chain().focus().undo().run()"
      >
        <Undo2Icon />
      </Button>
      <Button
        size="icon-xs"
        variant="ghost"
        type="button"
        title="重做"
        :disabled="!editor.can().redo()"
        @click="editor.chain().focus().redo().run()"
      >
        <Redo2Icon />
      </Button>
    </div>

    <!-- 划词浮动气泡栏（BubbleMenu + shadcn-vue Button） -->
    <BubbleMenu
      :editor="editor"
      :should-show="shouldShowBubble"
      :options="{ placement: 'top', offset: 8 }"
    >
      <div class="flex items-center gap-0.5 rounded-lg border bg-popover p-1 text-popover-foreground shadow-md">
        <Button
          size="xs"
          type="button"
          @mousedown.prevent
          @click="askAiFromSelection"
        >
          <SparklesIcon data-icon="inline-start" />
          问 AI
        </Button>

        <Separator orientation="vertical" class="mx-0.5 h-4" />

        <Button
          size="icon-xs"
          type="button"
          title="加粗"
          :variant="editor.isActive('bold') ? 'secondary' : 'ghost'"
          @mousedown.prevent
          @click="editor.chain().focus().toggleBold().run()"
        >
          <BoldIcon />
        </Button>
        <Button
          size="icon-xs"
          type="button"
          title="斜体"
          :variant="editor.isActive('italic') ? 'secondary' : 'ghost'"
          @mousedown.prevent
          @click="editor.chain().focus().toggleItalic().run()"
        >
          <ItalicIcon />
        </Button>
        <Button
          size="icon-xs"
          type="button"
          title="行内代码"
          :variant="editor.isActive('code') ? 'secondary' : 'ghost'"
          @mousedown.prevent
          @click="editor.chain().focus().toggleCode().run()"
        >
          <CodeIcon />
        </Button>
        <Button
          size="icon-xs"
          type="button"
          title="删除线"
          :variant="editor.isActive('strike') ? 'secondary' : 'ghost'"
          @mousedown.prevent
          @click="editor.chain().focus().toggleStrike().run()"
        >
          <StrikethroughIcon />
        </Button>
      </div>
    </BubbleMenu>

    <!-- 所见即所得滚动编辑画布 -->
    <ScrollArea class="min-h-0 flex-1 overflow-hidden">
      <div class="p-5" @click="editor.commands.focus()">
        <EditorContent :editor="editor" />
      </div>
    </ScrollArea>
  </div>
</template>
