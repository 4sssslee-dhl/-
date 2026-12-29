# 예고편 (안경용 유튜브 재생)

[RokidPipe](https://github.com/Anezium/RokidPipe)(NewPipe를 로키드 안경에 맞춘 앱, GPL-3.0)를 바탕으로 만든 한국어판입니다. NewPipe, RokidPipe, YouTube와 제휴하거나 승인받은 앱이 아닙니다.

바꾼 점: 한글 자판, 한글 메뉴, 첫 화면의 예고편 버튼 두 개, 한국 지역 기본값, NewPipeExtractor v0.27.2, 앱 이름과 ID.

소스 코드: RokidPipe 커밋 `2664b64`에 `korean.patch`를 적용한 것이 전체 소스입니다. 빌드할 때마다 전체 소스 묶음(`trailer-source.tar.gz`)도 설치 파일과 함께 올립니다. 라이선스는 GPL-3.0(`LICENSE`)입니다.

말로 찾기: 음성인식은 안경 안에서만 하고, 알아들은 글자만 유튜브 검색에 씁니다. 녹음은 저장하거나 보내지 않습니다.
- 엔진: [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) v2.0.4 (Apache-2.0). 빌드할 때 `app/libs/sherpa-onnx.aar`로 받습니다(주소는 `trailer.yml`).
- 한국어 모델: [icefall-asr-ksponspeech-zipformer-2024-06-24](https://huggingface.co/johnBamma/icefall-asr-ksponspeech-zipformer-2024-06-24) (Apache-2.0)의 sherpa-onnx 변환본. 수정 없이 릴리스에 함께 올립니다.
