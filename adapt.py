import sys

with open('app/src/main/java/com/realmanojpundir/youtubepro/ui/screens/player/PlayerScreen.kt', 'r', encoding='utf-8') as f:
    lines = f.readlines()

for i, l in enumerate(lines):
    if 'when (uiState) {' in l and 'if (isLandscape) Modifier.fillMaxHeight()' in lines[i-4]:
        player_start = i
        break

for i in range(player_start, player_start + 1000):
    if 'AnimatedVisibility(' in lines[i] and '// Metadata Area' in lines[i-1]:
        player_end = i - 3
        break

player_block = lines[player_start:player_end+1]
player_block.insert(-1, "                        else -> {}\n")

metadata_start = player_end + 13
for i in range(metadata_start, metadata_start + 1000):
    if '// Shared Download Dialog logic' in lines[i]:
        metadata_end = i - 5
        break

metadata_block = lines[metadata_start:metadata_end+1]

new_code = """
            val isTablet = LocalConfiguration.current.screenWidthDp >= 600
            val isSideBySide = isTablet && isLandscape

            val playerContent: @Composable () -> Unit = {
""" + "".join(player_block) + """
            }

            val metadataContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
""" + "".join(metadata_block) + """
            }

            if (isSideBySide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                            .background(Color.Black)
                    ) {
                        playerContent()
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = uiState !is PlayerUiState.Error,
                            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandHorizontally(),
                            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkHorizontally()
                        ) {
                            androidx.compose.foundation.lazy.LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
                            ) {
                                metadataContent()
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isLandscape) Modifier.fillMaxHeight()
                                else Modifier.statusBarsPadding().aspectRatio(16f / 9f)
                            )
                            .background(Color.Black)
                    ) {
                        playerContent()
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isLandscape && uiState !is PlayerUiState.Error,
                        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
                        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()
                    ) {
                        androidx.compose.foundation.lazy.LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                            metadataContent()
                        }
                    }
                }
            }
"""
replace_start = player_start - 15
replace_end = metadata_end + 4

lines[replace_start:replace_end+1] = [new_code]

with open('app/src/main/java/com/realmanojpundir/youtubepro/ui/screens/player/PlayerScreen.kt', 'w', encoding='utf-8') as f:
    f.writelines(lines)
print("Adaptive layout successfully written.")
