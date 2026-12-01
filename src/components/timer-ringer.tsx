import * as Linking from 'expo-linking';
import { useCallback, useEffect, useRef } from 'react';
import { Modal, Pressable, StyleSheet, View } from 'react-native';

import { ThemedText } from '@/components/themed-text';
import { Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';
import { useTimer } from '@/providers/timer';

export function TimerRinger() {
  const theme = useTheme();
  const { finished, dismissFinished, reset, start, configuredTotal } = useTimer();
  const handledUrlRef = useRef<string | null>(null);

  const restart = useCallback(() => {
    dismissFinished();
    if (configuredTotal > 0) start(configuredTotal);
    else reset();
  }, [configuredTotal, dismissFinished, reset, start]);

  useEffect(() => {
    const handleUrl = (url: string | null | undefined) => {
      if (!url) return;
      if (handledUrlRef.current === url) return;
      try {
        const parsed = Linking.parse(url);
        const action = String((parsed.queryParams?.action as string | undefined) ?? '');
        if (action !== 'dismiss' && action !== 'restart') return;
        handledUrlRef.current = url;
        if (action === 'dismiss') dismissFinished();
        if (action === 'restart') restart();
        setTimeout(() => { if (handledUrlRef.current === url) handledUrlRef.current = null; }, 1500);
      } catch {}
    };

    Linking.getInitialURL().then(handleUrl).catch(() => {});
    const sub = Linking.addEventListener('url', ({ url }) => handleUrl(url));
    return () => sub.remove();
  }, [dismissFinished, restart]);

  return (
    <Modal visible={finished} transparent animationType="fade" onRequestClose={dismissFinished}>
      <View style={styles.backdrop}>
        <View style={[styles.card, { backgroundColor: theme.background, borderColor: theme.backgroundSelected }]}>
          <ThemedText type="subtitle" style={styles.title}>Timer finished</ThemedText>
          <ThemedText style={styles.time}>00:00:00</ThemedText>
          <View style={styles.actions}>
            <Pressable accessibilityRole="button" onPress={dismissFinished} style={[styles.button, { borderColor: theme.backgroundSelected, backgroundColor: theme.backgroundElement }]}>
              <ThemedText type="smallBold">Dismiss</ThemedText>
            </Pressable>
            <Pressable accessibilityRole="button" onPress={restart} style={[styles.button, { borderColor: theme.text, backgroundColor: theme.text }]}>
              <ThemedText type="smallBold" style={{ color: theme.background }}>Restart</ThemedText>
            </Pressable>
          </View>
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: 'rgba(0,0,0,0.72)',
    alignItems: 'center',
    justifyContent: 'center',
    padding: Spacing.four,
  },
  card: {
    width: '100%',
    maxWidth: 360,
    borderWidth: StyleSheet.hairlineWidth,
    borderRadius: Spacing.four,
    paddingVertical: Spacing.five,
    paddingHorizontal: Spacing.four,
    alignItems: 'center',
    gap: Spacing.three,
  },
  title: { fontSize: 28, lineHeight: 34, fontWeight: '700' },
  time: { fontSize: 56, lineHeight: 64, fontWeight: '700', fontVariant: ['tabular-nums'] },
  actions: { flexDirection: 'row', gap: Spacing.three, marginTop: Spacing.three, width: '100%' },
  button: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: Spacing.four,
    borderRadius: Spacing.three,
    borderWidth: StyleSheet.hairlineWidth,
  },
});
