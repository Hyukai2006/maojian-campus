package com.fengkao.timetable.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

/**
 * 编辑个人资料：自定义昵称 + 头像。
 *
 * 昵称与头像只影响本机显示，不会改动教务同步到的真实姓名与学号；
 * 头像图片保存在应用私有目录，不上传。
 */
@Composable
internal fun EditProfilePage(
    nickname: String,
    realName: String,
    avatarFile: String,
    onNickname: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onClearAvatar: () -> Unit,
) {
    var draft by rememberSaveable(nickname) { mutableStateOf(nickname) }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 头像：点击换图
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(Modifier.clip(CircleShape).clickable { onPickAvatar() }) {
                StudentAvatar(
                    name = draft.ifBlank { realName },
                    large = true,
                    avatarFile = avatarFile,
                )
            }
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(BrandGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.PhotoCamera,
                    contentDescription = "更换头像",
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("点击头像更换图片", color = InkGray, fontSize = 12.sp)

        Spacer(Modifier.height(22.dp))

        // 昵称输入
        OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 16) draft = it },
            label = { Text("昵称") },
            placeholder = { Text(realName) },
            singleLine = true,
            supportingText = { Text("最多 16 字，留空则显示教务真实姓名", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextButton(
                onClick = { onNickname(draft); },
                modifier = Modifier.weight(1f),
            ) { Text("保存昵称", fontWeight = FontWeight.SemiBold) }
            if (avatarFile.isNotBlank()) {
                TextButton(onClick = { onClearAvatar() }, modifier = Modifier.weight(1f)) {
                    Text("恢复默认头像", color = InkMid)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(androidx.compose.ui.graphics.Color(0x141B8A6B))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("说明", color = InkDark, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("• 昵称与头像只在本机显示，不影响教务课表与成绩", color = InkMid, fontSize = 12.sp, lineHeight = 18.sp)
            Text("• 头像从相册选择后会自动裁剪为圆形并压缩", color = InkMid, fontSize = 12.sp, lineHeight = 18.sp)
            Text("• 图片仅保存在手机本地，不会上传任何服务器", color = InkMid, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}
