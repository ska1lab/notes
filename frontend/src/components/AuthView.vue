<script setup>
import { ref } from 'vue'
import { AlertCircleIcon, BookOpenIcon, SparklesIcon } from '@lucide/vue'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Field, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Separator } from '@/components/ui/separator'
import { Spinner } from '@/components/ui/spinner'
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { apiRequest, setToken } from '../api'

const emit = defineEmits(['authenticated'])

const mode = ref('login')
const username = ref('')
const password = ref('')
const nickname = ref('')
const loading = ref(false)
const errorMessage = ref('')
const fieldErrors = ref({ username: '', password: '' })

function fillDemo() {
  mode.value = 'login'
  username.value = 'demo'
  password.value = '123456'
  errorMessage.value = ''
  fieldErrors.value = { username: '', password: '' }
}

async function handleSubmit() {
  errorMessage.value = ''
  fieldErrors.value = {
    username: username.value.trim() ? '' : '请输入用户名',
    password: password.value ? '' : '请输入密码',
  }
  if (fieldErrors.value.username || fieldErrors.value.password) {
    return
  }

  loading.value = true
  try {
    const endpoint = mode.value === 'login' ? '/api/auth/login' : '/api/auth/register'
    const body =
      mode.value === 'login'
        ? { username: username.value.trim(), password: password.value }
        : {
            username: username.value.trim(),
            password: password.value,
            nickname: nickname.value.trim(),
          }

    const user = await apiRequest(endpoint, {
      method: 'POST',
      body: JSON.stringify(body),
    })
    setToken(user.tokenValue)
    emit('authenticated', user)
  } catch (err) {
    errorMessage.value = err.message || '认证失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="min-h-screen flex items-center justify-center bg-muted/40 p-6">
    <Card class="w-full max-w-md">
      <CardHeader class="gap-2">
        <div class="flex items-center gap-2 text-primary">
          <BookOpenIcon class="size-5" />
          <CardTitle class="text-xl">知拾 · 笔记复习助手</CardTitle>
        </div>
        <CardDescription>Spring Boot 4 · Spring AI · MyBatis-Plus · Sa-Token</CardDescription>
      </CardHeader>

      <CardContent class="flex flex-col gap-4">
        <Tabs v-model="mode" class="w-full">
          <TabsList class="grid w-full grid-cols-2">
            <TabsTrigger value="login">登录</TabsTrigger>
            <TabsTrigger value="register">注册</TabsTrigger>
          </TabsList>
        </Tabs>

        <Alert v-if="errorMessage" variant="destructive">
          <AlertCircleIcon />
          <AlertTitle>认证失败</AlertTitle>
          <AlertDescription>{{ errorMessage }}</AlertDescription>
        </Alert>

        <form id="auth-form" class="flex flex-col gap-4" @submit.prevent="handleSubmit">
          <FieldGroup>
            <Field :data-invalid="!!fieldErrors.username || undefined">
              <FieldLabel for="auth-username">用户名</FieldLabel>
              <Input
                id="auth-username"
                v-model="username"
                type="text"
                placeholder="请输入用户名"
                autocomplete="username"
                :aria-invalid="!!fieldErrors.username || undefined"
              />
              <FieldError v-if="fieldErrors.username">{{ fieldErrors.username }}</FieldError>
            </Field>

            <Field v-if="mode === 'register'">
              <FieldLabel for="auth-nickname">昵称（可选）</FieldLabel>
              <Input id="auth-nickname" v-model="nickname" type="text" placeholder="例如：小明同学" />
            </Field>

            <Field :data-invalid="!!fieldErrors.password || undefined">
              <FieldLabel for="auth-password">密码</FieldLabel>
              <Input
                id="auth-password"
                v-model="password"
                type="password"
                placeholder="请输入密码（注册至少 6 位）"
                autocomplete="current-password"
                :aria-invalid="!!fieldErrors.password || undefined"
              />
              <FieldError v-if="fieldErrors.password">{{ fieldErrors.password }}</FieldError>
            </Field>
          </FieldGroup>

          <Button type="submit" class="w-full" :disabled="loading">
            <Spinner v-if="loading" data-icon="inline-start" />
            {{ loading ? '提交中...' : mode === 'login' ? '登录进入工作台' : '注册并登录' }}
          </Button>
        </form>
      </CardContent>

      <Separator />

      <CardFooter class="justify-between text-xs text-muted-foreground">
        <span>内置演示账号：demo / 123456</span>
        <Button variant="ghost" size="xs" type="button" @click="fillDemo">
          <SparklesIcon data-icon="inline-start" />
          一键填充
        </Button>
      </CardFooter>
    </Card>
  </div>
</template>
