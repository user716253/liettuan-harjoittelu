<script>
(function () {
  if (!window.AndroidBridge) return;
  var utterances = {};
  var counter = 0;
  window.__ttsDone = function (id) {
    var u = utterances[id];
    if (u) {
      delete utterances[id];
      if (typeof u.onend === 'function') u.onend({});
    }
  };
  function Utterance(text) {
    this.text = text || '';
    this.lang = 'lt-LT';
    this.rate = 1;
    this.pitch = 1;
    this.voice = null;
    this.onend = null;
    this.onerror = null;
  }
  window.SpeechSynthesisUtterance = Utterance;
  window.speechSynthesis = {
    speaking: false,
    pending: false,
    paused: false,
    speak: function (u) {
      var id = 'u' + (++counter);
      utterances[id] = u;
      window.AndroidBridge.speak(u.text, u.lang || 'lt-LT', u.rate || 1, id);
    },
    cancel: function () {
      utterances = {};
      window.AndroidBridge.cancelSpeak();
    },
    pause: function () {},
    resume: function () {},
    getVoices: function () {
      return [{ lang: 'lt-LT', name: 'Lietuvių', default: true, localService: true, voiceURI: 'lt-LT' }];
    },
    addEventListener: function () {},
    removeEventListener: function () {}
  };

  var current = null;
  window.__srResult = function (alternatives, isFinal) {
    if (!current || typeof current.onresult !== 'function') return;
    var result = alternatives.map(function (t) { return { transcript: t, confidence: 0.9 }; });
    result.isFinal = !!isFinal;
    current.onresult({ results: [result], resultIndex: 0 });
  };
  window.__srError = function (code) {
    if (current && typeof current.onerror === 'function') current.onerror({ error: code });
  };
  window.__srEnd = function () {
    if (current && typeof current.onend === 'function') current.onend({});
  };
  function Recognition() {
    this.lang = 'lt-LT';
    this.interimResults = false;
    this.continuous = false;
    this.maxAlternatives = 1;
    this.onresult = null;
    this.onerror = null;
    this.onend = null;
    this.onstart = null;
  }
  Recognition.prototype.start = function () {
    current = this;
    if (typeof this.onstart === 'function') this.onstart({});
    window.AndroidBridge.startRecognition(this.lang || 'lt-LT');
  };
  Recognition.prototype.stop = function () { window.AndroidBridge.stopRecognition(); };
  Recognition.prototype.abort = function () { window.AndroidBridge.abortRecognition(); };
  window.SpeechRecognition = Recognition;
  window.webkitSpeechRecognition = Recognition;
})();

// Suorituskyky: heikommilla puhelimilla kevennetään tehosteita automaattisesti.
(function () {
  try {
    var nav = window.navigator || {};
    var lowMemory = nav.deviceMemory && nav.deviceMemory <= 2;
    var fewCores = nav.hardwareConcurrency && nav.hardwareConcurrency <= 4;
    var saveData = nav.connection && nav.connection.saveData;
    var reducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (!(lowMemory || fewCores || saveData || reducedMotion)) return;
    var style = document.createElement('style');
    style.textContent =
      '*,*::before,*::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important;' +
      'animation-duration:0.01ms!important;animation-iteration-count:1!important;' +
      'transition-duration:0.01ms!important;scroll-behavior:auto!important}';
    (document.head || document.documentElement).appendChild(style);
  } catch (e) { /* tehosteiden kevennys on valinnainen */ }
})();
</script>
