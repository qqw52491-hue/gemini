<script setup lang="ts">
import { ref, computed } from 'vue'
import { Plus, ArrowLeft, ArrowRight, Clock, User } from '@element-plus/icons-vue'

// --- Mock Data ---
const rooms = ref([
  { id: 1, name: '会议室 A (10人)', color: 'bg-blue-500' },
  { id: 2, name: '会议室 B (6人)', color: 'bg-emerald-500' },
  { id: 3, name: '多功能厅 (30人)', color: 'bg-indigo-500' },
  { id: 4, name: 'VIP 接待室', color: 'bg-amber-500' },
  { id: 5, name: '头脑风暴室', color: 'bg-rose-500' },
])

const currentDate = ref(new Date())

// Helper to get formatted date string YYYY-MM-DD
function getDateString(d: Date) {
  const year = d.getFullYear()
  const month = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const bookings = ref([
  { id: 1, roomId: 1, title: '产品研发例会', user: '张三', startTime: '09:00', endTime: '10:30', type: 'internal', date: getDateString(new Date()) },
  { id: 2, roomId: 2, title: '面试 - Java开发', user: '李四', startTime: '10:00', endTime: '11:00', type: 'hiring', date: getDateString(new Date()) },
  { id: 3, roomId: 1, title: '客户演示', user: '王五', startTime: '13:00', endTime: '14:30', type: 'external', date: getDateString(new Date()) },
  { id: 4, roomId: 3, title: '全员大会', user: '赵六', startTime: '14:00', endTime: '16:00', type: 'internal', date: getDateString(new Date()) },
  { id: 5, roomId: 4, title: 'CEO 访谈', user: 'Admin', startTime: '09:30', endTime: '11:30', type: 'confidential', date: getDateString(new Date()) },
  { id: 6, roomId: 5, title: '设计评审', user: '设计组', startTime: '15:00', endTime: '17:00', type: 'internal', date: getDateString(new Date()) },
])

// --- Configuration ---
const startHour = 8 // 8:00
const endHour = 19 // 19:00
const timeSlots = computed(() => {
  const slots = []
  for (let i = startHour; i <= endHour; i++) {
    slots.push(`${i.toString().padStart(2, '0')}:00`)
  }
  return slots
})

const dialogVisible = ref(false)
const newBookingForm = ref({
  title: '',
  roomId: 1,
  user: 'Admin',
  date: new Date(),
  timeRange: [new Date(2000, 1, 1, 9, 0), new Date(2000, 1, 1, 10, 0)],
  type: 'internal'
})

// --- Helper Functions ---

function changeDate(days: number) {
  const newDate = new Date(currentDate.value)
  newDate.setDate(newDate.getDate() + days)
  currentDate.value = newDate
}

// Calculate position and width based on time
function getBookingStyle(booking: any) {
  const [startH, startM] = booking.startTime.split(':').map(Number)
  const [endH, endM] = booking.endTime.split(':').map(Number)

  const startMinutes = (startH - startHour) * 60 + startM
  const endMinutes = (endH - startHour) * 60 + endM
  const totalMinutes = (endHour - startHour + 1) * 60

  const left = (startMinutes / totalMinutes) * 100
  const width = ((endMinutes - startMinutes) / totalMinutes) * 100

  return {
    left: `${left}%`,
    width: `${width}%`
  }
}

function getBookingColor(type: string) {
  switch (type) {
    case 'internal': return 'bg-blue-100/90 text-blue-700 border-l-4 border-blue-500 hover:bg-blue-200'
    case 'external': return 'bg-purple-100/90 text-purple-700 border-l-4 border-purple-500 hover:bg-purple-200'
    case 'hiring': return 'bg-green-100/90 text-green-700 border-l-4 border-green-500 hover:bg-green-200'
    case 'confidential': return 'bg-amber-100/90 text-amber-700 border-l-4 border-amber-500 hover:bg-amber-200'
    default: return 'bg-gray-100 text-gray-700 border-l-4 border-gray-500'
  }
}

function formatDate(date: Date) {
  return date.toLocaleDateString('zh-CN', { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' })
}

function openBookingDialog() {
  newBookingForm.value.date = currentDate.value
  dialogVisible.value = true
}

function submitBooking() {
  if (!newBookingForm.value.title) {
    ElMessage.error('请输入会议主题')
    return
  }
  const range = newBookingForm.value.timeRange
  if (!range || !range[0] || !range[1]) {
      ElMessage.error('请选择时间')
      return;
  }
  
  const startObj = range[0]
  const endObj = range[1]
  const startTime = `${String(startObj.getHours()).padStart(2, '0')}:${String(startObj.getMinutes()).padStart(2, '0')}`
  const endTime = `${String(endObj.getHours()).padStart(2, '0')}:${String(endObj.getMinutes()).padStart(2, '0')}`

  const existingBooking = bookings.value.filter(b => b.roomId === newBookingForm.value.roomId && b.date === getDateString(newBookingForm.value.date))
  for (const booking of existingBooking) {
   if (booking.endTime > startTime && booking.startTime < endTime) {
    ElMessage.error('会议室已被预定')
    return
   }
  }

  bookings.value.push({
    id: Date.now(),
    roomId: newBookingForm.value.roomId,
    title: newBookingForm.value.title,
    user: newBookingForm.value.user,
    startTime: startTime,
    endTime: endTime,
    type: newBookingForm.value.type,
    date: getDateString(newBookingForm.value.date)
  })
  

  dialogVisible.value = false
  ElMessage.success('预定成功')
  // Switch view to the date of the new booking so user can see it
  currentDate.value = newBookingForm.value.date
}

// --- Drag & Drop Logic ---
const dragState = ref<{
  isDragging: boolean;
  mode: 'move' | 'resize';
  bookingId: number | null;
  startX: number;
  startY: number;
  offsetPixelsX: number;
  offsetPixelsY: number;
  originalStartMinutes: number;
  originalDurationMinutes: number;
  pixelsPerMinute: number;
  initialWidthPixels: number;
  originalRoomId: number | null;
  targetRoomId: number | null;
}>({
  isDragging: false,
  mode: 'move',
  bookingId: null,
  startX: 0,
  startY: 0,
  offsetPixelsX: 0,
  offsetPixelsY: 0,
  originalStartMinutes: 0,
  originalDurationMinutes: 0,
  pixelsPerMinute: 0,
  initialWidthPixels: 0,
  originalRoomId: null,
  targetRoomId: null
})

function timeToMinutes(timeStr: string) {
  const parts = timeStr.split(':').map(Number)
  const h = parts[0] ?? 0
  const m = parts[1] ?? 0
  return (h - startHour) * 60 + m
}

function minutesToTimeStr(totalMinutes: number) {
  const h = Math.floor(totalMinutes / 60) + startHour
  const m = Math.floor(totalMinutes % 60)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`
}

function handleDragStart(event: MouseEvent, booking: any, mode: 'move' | 'resize' = 'move') {
  event.stopPropagation() // Prevent bubbling
  
  const targetBlock = (event.target as HTMLElement).closest('.group\\/booking') as HTMLElement
  if (!targetBlock) return

  const container = targetBlock.parentElement as HTMLElement
  const containerWidth = container.getBoundingClientRect().width
  const totalMinutes = (endHour - startHour + 1) * 60
  
  dragState.value = {
    isDragging: true,
    mode: mode,
    bookingId: booking.id,
    startX: event.clientX,
    startY: event.clientY,
    offsetPixelsX: 0,
    offsetPixelsY: 0,
    originalStartMinutes: timeToMinutes(booking.startTime),
    originalDurationMinutes: timeToMinutes(booking.endTime) - timeToMinutes(booking.startTime),
    pixelsPerMinute: containerWidth / totalMinutes,
    initialWidthPixels: targetBlock.getBoundingClientRect().width,
    originalRoomId: booking.roomId,
    targetRoomId: booking.roomId
  }

  // Add global listeners
  document.addEventListener('mousemove', handleDragMove)
  document.addEventListener('mouseup', handleDragEnd)
}

function handleDragMove(event: MouseEvent) {
  if (!dragState.value.isDragging) return
  
  dragState.value.offsetPixelsX = event.clientX - dragState.value.startX
  
  // Only allow vertical movement in 'move' mode
  if (dragState.value.mode === 'move') {
    dragState.value.offsetPixelsY = event.clientY - dragState.value.startY
    
    // Detect which room we are hovering over
    const elementUnderCursor = document.elementFromPoint(event.clientX, event.clientY)
    const trackElement = elementUnderCursor?.closest('.timeline-track') as HTMLElement
    if (trackElement && trackElement.dataset.roomId) {
      dragState.value.targetRoomId = Number(trackElement.dataset.roomId)
    }
  }
}

function handleDragEnd() {
  if (!dragState.value.isDragging) return
  
  const { mode, offsetPixelsX, pixelsPerMinute, originalStartMinutes, originalDurationMinutes, initialWidthPixels, targetRoomId } = dragState.value
  
  let newStartMinutes = originalStartMinutes
  let newEndMinutes = originalStartMinutes + originalDurationMinutes

  const deltaMinutes = Math.round(offsetPixelsX / pixelsPerMinute / 15) * 15 // Snap to 15 min

  if (mode === 'move') {
     newStartMinutes += deltaMinutes
     newEndMinutes += deltaMinutes
  } else {
     // Resize
     newEndMinutes += deltaMinutes
     if (newEndMinutes <= newStartMinutes) newEndMinutes = newStartMinutes + 15
  }

  // Bounds check
  const maxMinutes = (endHour - startHour + 1) * 60
  
  if (newStartMinutes >= 0 && newEndMinutes <= maxMinutes) {
     const newStartTime = minutesToTimeStr(newStartMinutes)
     const newEndTime = minutesToTimeStr(newEndMinutes)
     const bookingId = dragState.value.bookingId
     
     // Find the booking
     const bookingIndex = bookings.value.findIndex(b => b.id === bookingId)
     if (bookingIndex !== -1) {
        const booking = bookings.value[bookingIndex]
        if (!booking) return
        const finalRoomId = (mode === 'move' && targetRoomId) ? targetRoomId : booking.roomId

        // Collision check
        const hasCollision = bookings.value.some(b => {
           if (b.id === booking.id) return false
           // Check collision in the TARGET room
           if (b.roomId !== finalRoomId || b.date !== booking.date) return false
           return (b.endTime > newStartTime && b.startTime < newEndTime)
        })

        if (!hasCollision) {
           booking.startTime = newStartTime
           booking.endTime = newEndTime
           
           if (booking.roomId !== finalRoomId) {
             booking.roomId = finalRoomId
             ElMessage.success('会议室变更成功')
           } else {
             ElMessage.success(mode === 'move' ? '时间平移成功' : '时长调整成功')
           }

        } else {
           ElMessage.error('调整失败：时间段或会议室冲突')
        }
     }
  }

  // Reset
  dragState.value.isDragging = false
  dragState.value.bookingId = null
  dragState.value.offsetPixelsX = 0
  dragState.value.offsetPixelsY = 0
  dragState.value.targetRoomId = null
  
  document.removeEventListener('mousemove', handleDragMove)
  document.removeEventListener('mouseup', handleDragEnd)
}

</script>

<template>
  <div class="h-full flex flex-col gap-6">
    <!-- Header Controls -->
    <div class="flex justify-between items-center bg-white p-4 rounded-2xl shadow-sm border border-gray-100">
      <div class="flex items-center gap-4">
        <h1 class="text-2xl font-bold text-gray-800">会议室排期</h1>
        <div class="flex items-center gap-2 bg-gray-50 rounded-lg p-1 border border-gray-200">
           <el-button :icon="ArrowLeft" size="small" circle plain @click="changeDate(-1)" />
           <span class="px-3 font-medium text-gray-600 min-w-[140px] text-center">{{ formatDate(currentDate) }}</span>
           <el-button :icon="ArrowRight" size="small" circle plain @click="changeDate(1)" />
        </div>
        <el-button size="small" plain @click="currentDate = new Date()">今天</el-button>
      </div>
      <div>
        <el-button type="primary" size="large" :icon="Plus" @click="openBookingDialog" class="!rounded-xl shadow-lg shadow-blue-200">
          新建预定
        </el-button>
      </div>
    </div>

    <!-- Schedule Chart -->
    <div class="flex-1 overflow-hidden bg-white rounded-2xl shadow-sm border border-gray-100 flex flex-col relative">
      
      <!-- Timeline Header -->
      <div class="flex border-b border-gray-100 bg-gray-50/50 sticky top-0 z-20">
        <div class="w-48 shrink-0 p-4 font-semibold text-gray-500 border-r border-gray-100 bg-gray-50 flex items-center justify-center">
          会议室 / 时间
        </div>
        <div class="flex-1 flex relative h-14">
           <div 
             v-for="(time, index) in timeSlots" 
             :key="time"
             class="flex-1 border-r border-gray-100 text-xs text-gray-400 font-medium flex items-end pb-2 pl-2 relative group"
           >
             {{ time }}
             <!-- Hour Marker Line (Visual Guide) -->
             <div class="absolute bottom-0 left-0 w-px h-2 bg-gray-300"></div>
           </div>
        </div>
      </div>

      <!-- Schedule Body -->
      <div class="flex-1 overflow-y-auto overflow-x-hidden relative">
        <!-- Current Time Indicator Line (Only show if date is today) -->
        <div v-if="getDateString(currentDate) === getDateString(new Date())" class="absolute top-0 bottom-0 z-30 border-l border-red-400 pointer-events-none" style="left: 20%">
           <div class="bg-red-500 text-white text-[10px] px-1 py-0.5 rounded absolute -top-1.5 -translate-x-1/2">
             {{ new Date().getHours() }}:{{ String(new Date().getMinutes()).padStart(2, '0') }}
           </div>
        </div>

        <div v-for="room in rooms" :key="room.id" class="flex border-b border-gray-50 hover:bg-gray-50/30 transition-colors group">
          
          <!-- Room Label -->
          <div class="w-48 shrink-0 p-4 border-r border-gray-100 flex items-center gap-3 bg-white z-10">
            <div :class="`w-3 h-3 rounded-full ${room.color} shadow-sm`"></div>
            <div>
              <div class="font-medium text-gray-700">{{ room.name }}</div>
              <div class="text-xs text-gray-400 mt-0.5">设施正常</div>
            </div>
          </div>

          <!-- Timeline Track -->
          <div 
            class="timeline-track flex-1 relative h-20 bg-[linear-gradient(90deg,transparent_calc(100%-1px),#f3f4f6_100%)] bg-[length:calc(100%/12)_100%]"
            :data-room-id="room.id"
          >
             
             <!-- Bookings for this room AND this date -->
             <el-tooltip 
               v-for="booking in bookings.filter(b => b.roomId === room.id && b.date === getDateString(currentDate))" 
               :key="booking.id"
               :disabled="dragState.isDragging" 
             >
               <template #content>
                 <div class="space-y-1">
                   <div class="font-bold text-sm">{{ booking.title }}</div>
                   <div class="text-xs flex items-center gap-2">
                      <el-icon><Clock /></el-icon>
                      {{ booking.startTime }} - {{ booking.endTime }}
                   </div>
                   <div class="text-xs flex items-center gap-2">
                      <el-icon><User /></el-icon>
                      {{ booking.user }} | {{ booking.type === 'internal' ? '内部会议' : booking.type === 'external' ? '外部客户' : booking.type === 'hiring' ? '面试招聘' : '保密会议' }}
                   </div>
                 </div>
               </template>
               <div 
                 class="group/booking absolute top-2 bottom-2 rounded-lg px-3 py-1 cursor-grab active:cursor-grabbing transition-all hover:brightness-95 hover:shadow-md hover:z-20 min-w-[40px] overflow-hidden whitespace-nowrap flex flex-col justify-center select-none"
                 :class="[
                    getBookingColor(booking.type), 
                    booking.title.length > 6 ? 'text-[10px]' : 'text-xs',
                    dragState.isDragging && dragState.bookingId === booking.id ? 'z-50 shadow-xl ring-2 ring-black/20' : ''
                 ]"
                 :style="{
                    ...getBookingStyle(booking),
                    transform: dragState.isDragging && dragState.bookingId === booking.id && dragState.mode === 'move' ? `translate(${dragState.offsetPixelsX}px, ${dragState.offsetPixelsY}px)` : 'none',
                    width: dragState.isDragging && dragState.bookingId === booking.id && dragState.mode === 'resize' ? `${dragState.initialWidthPixels + dragState.offsetPixelsX}px` : getBookingStyle(booking).width,
                    transition: dragState.isDragging && dragState.bookingId === booking.id ? 'none' : 'all 0.2s',
                    zIndex: dragState.isDragging && dragState.bookingId === booking.id ? 100 : 'auto',
                    pointerEvents: dragState.isDragging && dragState.bookingId === booking.id ? 'none' : 'auto'
                 }"
                 @mousedown="handleDragStart($event, booking, 'move')"
               >
                  <div class="font-bold truncate flex items-center gap-1 leading-tight pointer-events-none">
                     {{ booking.title }}
                  </div>
                  <div class="opacity-75 flex items-center gap-1 mt-0.5 truncate text-[10px] pointer-events-none" v-if="booking.title.length <= 10">
                     <el-icon><User /></el-icon> {{ booking.user }}
                     <span class="mx-0.5 opacity-50">|</span>
                     <el-icon><Clock /></el-icon> {{ booking.startTime }}
                  </div>

                  <!-- Resize Handle (Right Edge) -->
                  <div 
                    class="absolute top-0 bottom-0 right-0 w-3 cursor-col-resize hover:bg-black/10 transition-colors z-20 flex items-center justify-center opacity-0 group-hover/booking:opacity-100"
                    @mousedown.stop="handleDragStart($event, booking, 'resize')"
                  >
                     <div class="w-1 h-3 bg-black/20 rounded-full"></div>
                  </div>
               </div>
             </el-tooltip>

             <!-- Empty Slot Hover Effect (Optional Interactive Layer) -->
             <div class="absolute inset-0 opacity-0 group-hover:opacity-10 pointer-events-none bg-blue-50"></div>
          </div>
        </div>
      </div>
    </div>

    <!-- Booking Dialog -->
    <el-dialog v-model="dialogVisible" title="新建会议预定" width="500px" draggable>
      <el-form label-width="80px">
        <el-form-item label="会议主题">
          <el-input v-model="newBookingForm.title" placeholder="请输入会议主题" />
        </el-form-item>
        <el-form-item label="预定人">
          <el-input v-model="newBookingForm.user" placeholder="预定人姓名" />
        </el-form-item>
        <el-form-item label="会议室">
          <el-select v-model="newBookingForm.roomId" placeholder="选择会议室">
            <el-option v-for="room in rooms" :key="room.id" :label="room.name" :value="room.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期">
            <el-date-picker v-model="newBookingForm.date" type="date" placeholder="选择日期" style="width: 100%" :clearable="false"/>
        </el-form-item>
        <el-form-item label="时间">
            <el-time-picker
                v-model="newBookingForm.timeRange"
                is-range
                range-separator="至"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                format="HH:mm"
                style="width: 100%"
            />
        </el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="newBookingForm.type">
            <el-radio value="internal">内部会议</el-radio>
            <el-radio value="external">外部客户</el-radio>
            <el-radio value="hiring">面试招聘</el-radio>
            <el-radio value="confidential">保密会议</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitBooking">确定预定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
/* Custom Scrollbar for sleek look */
::-webkit-scrollbar {
  width: 6px;
  height: 6px;
}
::-webkit-scrollbar-track {
  background: transparent;
}
::-webkit-scrollbar-thumb {
  background: #e5e7eb;
  border-radius: 3px;
}
::-webkit-scrollbar-thumb:hover {
  background: #d1d5db;
}
</style>
