#!/usr/bin/env python3
"""Offline regression runner. Requires JDK javac or --ecj path/to/ecj.jar; never downloads."""
from pathlib import Path
import argparse,subprocess,sys
p=argparse.ArgumentParser();p.add_argument('--ecj',type=Path);a=p.parse_args()
root=Path(__file__).resolve().parents[1];src=root/'app/src/main/java/mz/bam/seeky/android';out=root/'build/test-classes';out.mkdir(parents=True,exist_ok=True)
names=['PageDeck','MarkSync','BibleUsx','TaskTime','ShellPaths','NotepadAiText','NotepadDoc','NotepadExport','NotepadText','LyricsText','EbookConvert','BibleStudyCore','BibleGame','BibleEpubText','StudyEvidence','StudyCards','WorkspaceEpoch','BibleHtml','WavCues','PronunciationRules','BiblePlainText','BibleEncoding','BibleText','BibleReferences','SpeechLayout','SpeechSeek','EpubLayout','BackgroundWave','CheckpointWave','BackgroundMixer','AudioTitles','WavInfo','SpeechText','SpeechNormalizer','WaveJoiner','DiagnosticTrace','SpeechCursor','SpeechChunks','SpeechPolicy','ReaderAppearance','ThemeColors','FileVisual','FocusClock','ImageBudget','FlashQuery','Translations','Rules','ContentText','DiskWalker','LatestWork','ChangeQueue','FolderSnapshot','GenerationWindow','FileTransfer','ExplorerOrder','FileRecord','FileOrder','MediaFormats','BookArchive','OverlayRecovery','SafeTrash','ReaderLayout','CsvFields','StudyText','StudySchedule','StudyFiles','CloudProtocol','CloudChunks','TextSearch','JsonBudget','BibleFinder','BibleTopics']
sources=[src/(n+'.java') for n in names]+sorted((root/'tests').glob('*Test.java'))
compiler=['java','-jar',str(a.ecj.resolve()),'-8','-proc:none','-warn:none'] if a.ecj else ['javac','-source','8','-target','8']
subprocess.run(compiler+['-d',str(out)]+[str(f) for f in sources],check=True)
for name in ['PageDeck5107Test','MarkSync5106Test','BibleTopics580Test','BibleImport565Test','TaskTime563Test','ShellPaths544Test','NotepadAi540Test','NotepadDoc539Test','NotepadText538Test','LyricsText537Test','EbookConvert536Test','BibleStudy529Test','BibleReferences528Test','CategoryRulesTest','SpeechNormalizerTest','BibleEpubImportTest','BibleImportTest','PlusCoreTest','BibleReferencesTest','SpeechStructureTest','EpubLayoutTest','StudioAudioTest','AudioNamingTest','WaveJoinerTest','DiagnosticTraceTest','SpeechReadingTest','VisualPolicyTest','PerformanceCoreTest','CoreTest','DiskWalkerTest','LatestWorkTest','DiscoveryTest','GenerationWindowTest','FileTransferTest','ReaderCoreTest','OrderingTest','TrashTest','CsvTest','StudyTextTest','StudyScheduleTest','StudyFilesTest','CloudProtocolTest','CoreStabilityTest','TextSearchTest','BibleFinder560Test']:
 subprocess.run(['java','-cp',str(out),'mz.bam.seeky.android.'+name],check=True)
subprocess.run([sys.executable,str(root/'tests/catalog_test.py')],check=True)

subprocess.run([sys.executable,str(root/'tests/metadata_test.py')],check=True)

subprocess.run([sys.executable,str(root/'tests/collections_activity_test.py')],check=True)

subprocess.run([sys.executable,str(root/'tests/reader_store_test.py')],check=True)

subprocess.run([sys.executable,str(root/'tests/pdf_host_check.py')]+(['--ecj',str(a.ecj.resolve())] if a.ecj else []),check=True)
subprocess.run([sys.executable,str(root/'tests/study_store_test.py')],check=True)
subprocess.run([sys.executable,str(root/'tests/sign_update_test.py')],check=True)
subprocess.run([sys.executable,str(root/'tools/sbom.py'),'--check'],check=True)
subprocess.run([sys.executable,str(root/'tests/cloud_state_test.py')],check=True)
desk=(root/'desktop/src/mz/bam/seeky/android/PageWriter.java').read_text(encoding='utf-8');phone=(src/'PageWriter.java').read_text(encoding='utf-8').replace('com.tom_roush.pdfbox','org.apache.pdfbox')
if desk!=phone:sys.exit('PageWriter: as copias do telemovel e do computador sao diferentes')
print('PAGE WRITER TWINS PASS',flush=True)
# DADOS-01: o texto das notas so se le pelo NotepadStore; todas as outras classes passam pelo NoteVault.
# BackupInventory lê as notas para a cópia, e é ela que tira as bloqueadas quando não há palavra-passe.
import re
direct=re.compile(r'raw\("notes"|write\("notes"|\b(?:query|rawQuery)\("notes"|FROM notes\b(?! WHERE "\+)')
leaks=[f.name for f in sorted(src.glob('*.java')) if f.name not in ('NotepadStore.java','NoteVault.java','StudyStore.java','BackupInventory.java') and direct.search(f.read_text(encoding='utf-8'))]
if leaks:sys.exit('Notas lidas sem passar pelo NoteVault: '+', '.join(leaks))
print('NOTE VAULT PASS',flush=True)
print('ALL CHECKS COMPLETED',flush=True)
