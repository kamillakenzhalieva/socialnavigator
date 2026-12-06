(function () {
  'use strict';
  var h = React.createElement;
  var useState = React.useState;
  var useEffect = React.useEffect;
  var useRef = React.useRef;
  var sections = {
    hero: ['Обложка', 'На фоне', 'Текст и фото', 'Компактный баннер'],
    about: ['О центре', 'Рассказ и факты', 'Миссия в две колонки', 'Фотопортрет'],
    methods: ['Методики', 'Карточки', 'Этапы по порядку'],
    services: ['Услуги и программы', 'Витрина', 'Прайс-лист'],
    team: ['Команда', 'Карточки специалистов', 'Компактный список'],
    gallery: ['Галерея', 'Фотосетка', 'Крупный кадр и миниатюры'],
    accessibility: ['Доступная среда', 'Карточки условий', 'Текстовый список'],
    faq: ['Вопросы и истории', 'Вопросы и ответы', 'Карточки историй'],
    contacts: ['Контакты', 'Контакты и часы', 'Компактный футер'],
    cta: ['Призыв к действию', 'По центру', 'Слева'],
    quote: ['Текст и цитата', 'Цитата', 'Текст']
  };
  var labels = Object.fromEntries(Object.entries(sections).map(function (entry) {return [entry[0],entry[1][0]];}));
  var themeNames = {blue:'Социальный синий', warm:'Тёплый песочный', teal:'Мятный баланс', violet:'Лавандовый', graphite:'Графит'};
  var themeColors = {blue:'#2462e2', warm:'#af5826', teal:'#067b88', violet:'#663dbd', graphite:'#414956'};
  var groups = {
    about:['Факт','title:Цифра или факт','description:Пояснение'],
    methods:['Методика','title:Название','description:Описание'],
    services:['Программа','title:Название','description:Описание','age:Возраст','format:Формат','provisionType:Условия оплаты','mediaId:Фото'],
    team:['Специалист','name:ФИО','role:Должность','experience:Стаж','education:Образование','qualification:Квалификация','specialty:Специализация','photoMediaId:Портрет'],
    gallery:['Фотография','mediaId:Изображение','caption:Подпись'],
    accessibility:['Условие','title:Условие','condition:Доступность','caption:Описание','mediaId:Фото'],
    faq:['Запись','title:Вопрос или автор истории','description:Ответ или история']
  };
  var fields = {
    hero:['subtitle:Подзаголовок','tags:Направления','logoMediaId:Логотип','coverMediaId:Обложка','buttonLabel:Текст кнопки','buttonUrl:Ссылка кнопки','address:Адрес','contactPhone:Телефон','contactEmail:Email','websiteUrl:Сайт','socialUrl:Соцсеть'],
    about:['text:Рассказ','mission:Миссия','photoMediaId:Фото или логотип'],
    methods:['text:Введение'], accessibility:['text:Описание'],
    contacts:['address:Адрес','contactPhone:Телефон','contactEmail:Email','hours:Режим работы','websiteUrl:Сайт','socialUrl:Мессенджер или соцсеть'],
    cta:['text:Описание','buttonLabel:Текст кнопки','buttonUrl:Ссылка кнопки'],
    quote:['text:Текст','author:Автор или источник']
  };
  function options(entries) {
    return Object.entries(entries).map(function (pair) {return {value:pair[0],label:pair[1]};});
  }
  var maxImageBytes = 5 * 1024 * 1024;

  function id() {
    if (window.crypto && window.crypto.randomUUID) return window.crypto.randomUUID();
    return 'block-' + Date.now() + '-' + Math.random().toString(36).slice(2);
  }
  function defaultData(type) {
    if (type === 'hero') return {title:'Название вашей организации',subtitle:'Коротко расскажите, чем вы помогаете',contactPhone:'',contactEmail:'',address:'',websiteUrl:'',socialUrl:'',logoMediaId:'',coverMediaId:''};
    if (type === 'services' || type === 'team' || type === 'gallery') return {title:labels[type],items:[]};
    if (type === 'accessibility') return {title:labels[type],text:'',items:[]};
    return {title:labels[type],text:''};
  }
  function makeBlock(type) { return {id:id(),type:type,visible:true,data:defaultData(type)}; }
  function humanError(error) { return error && error.message ? error.message : 'Произошла ошибка. Попробуйте ещё раз.'; }
  async function api(path, options, csrf, retried) {
    var init = Object.assign({credentials:'same-origin'}, options || {});
    init.headers = Object.assign({}, init.headers || {});
    if (init.method && init.method !== 'GET' && csrf) init.headers[csrf.headerName] = csrf.token;
    var response = await fetch(path, init);
    if (response.status === 403 && csrf && init.method && init.method !== 'GET' && !retried) {
      var freshToken = await api('/landings/api/csrf');
      Object.assign(csrf, freshToken);
      return api(path, options, csrf, true);
    }
    if (!response.ok) {
      var body = await response.json().catch(function () { return {}; });
      var message = body.message || body.detail || body.error || ('Ошибка запроса: ' + response.status);
      if (response.status === 403 && body.error === 'CSRF_INVALID') message = 'Не удалось подтвердить действие ' + (init.method || 'GET') + ' ' + path + ': устарел защитный токен. Обновите страницу и попробуйте снова.';
      else if (response.status === 403) message = 'Доступ запрещён для ' + (init.method || 'GET') + ' ' + path + '. Проверьте, что вы вошли как организация или специалист.';
      if (response.status === 401) message = 'Сессия входа не найдена для ' + path + '. Войдите через основной сервис и снова откройте конструктор.';
      var failure = new Error(message);
      failure.status = response.status;
      throw failure;
    }
    return response.json();
  }
  function Button(text, onClick, className, disabled, title) {
    return h('button',{type:'button',className:'btn ' + (className || 'btn-light'),onClick:onClick,disabled:disabled,title:title},text);
  }
  function Field(props) {
    var control = props.multiline
      ? h('textarea',{className:'textarea',value:props.value || '',onChange:function (event) { props.onChange(event.target.value); },placeholder:props.placeholder || '',maxLength:props.maxLength || 10000})
      : h('input',{className:'input',type:props.type || 'text',value:props.value == null ? '' : props.value,onChange:function (event) { props.onChange(event.target.value); },placeholder:props.placeholder || '',maxLength:props.maxLength || 1000,min:props.min});
    return h('label',{className:'field'},h('span',{className:'field-label'},props.label),control);
  }
  function SelectField(props) {
    return h('label',{className:'field'},h('span',{className:'field-label'},props.label),h('select',{className:'select',value:props.value || '',onChange:function (event) { props.onChange(event.target.value); }},props.options.map(function (option) { return h('option',{key:option.value,value:option.value},option.label); })));
  }
  function MediaPicker(props) {
    var media = props.media.find(function (asset) { return asset.id === props.value; });
    return h('div',{className:'field'},
      h('span',{className:'field-label'},props.label),
      h('div',{className:'media-picker'},
        media && h('img',{className:'media-thumb',src:media.url,alt:''}),
        h('select',{className:'select',value:props.value || '',onChange:function (event) { props.onChange(event.target.value); }},
          h('option',{value:''},'Без изображения'),
          props.media.map(function (asset) { return h('option',{key:asset.id,value:asset.id},asset.filename); })),
        h('label',{className:'btn btn-outline btn-small upload-label'},'↑ Загрузить',
          h('input',{type:'file',accept:'image/png,image/jpeg',onChange:async function (event) {
            var input = event.currentTarget;
            var file = input.files && input.files[0];
            if (file) await props.upload(file, props.onChange);
            input.value = '';
          }}))));
  }
  function Preview(props) {
    var [html,setHtml] = useState('');
    var [failure,setFailure] = useState('');
    var [attempt,setAttempt] = useState(0);
    var scrollPosition = useRef(0);
    useEffect(function () {
      var controller = new AbortController();
      var timer = setTimeout(async function () {
        try {
          var result = await api('/landings/api/my/landing/preview', {
            method:'POST', headers:{'Content-Type':'application/json'},
            signal:controller.signal, body:JSON.stringify(props.document)
          }, props.csrf);
          if (!controller.signal.aborted) {setHtml(result.html);setFailure('');}
        } catch (error) {
          if (!controller.signal.aborted) setFailure(humanError(error));
        }
      }, 240);
      return function () {clearTimeout(timer);controller.abort();};
    },[props.document,props.csrf,attempt]);
    return h(React.Fragment,null,
      failure && h('div',{role:'alert',className:'alert'},failure,Button('Повторить',function () {setAttempt(attempt+1);})),
      h('iframe',{title:'Живой предпросмотр страницы',className:'page-canvas',sandbox:'allow-same-origin allow-popups allow-popups-to-escape-sandbox',srcDoc:html,onLoad:function (event) {
        var frame = event.currentTarget.contentWindow;
        frame.scrollTo(0,scrollPosition.current);
        frame.addEventListener('scroll',function () {scrollPosition.current=frame.scrollY;},{passive:true});
      }}));
  }
  function App() {
    var [profile,setProfile] = useState(null);
    var [csrf,setCsrf] = useState(null);
    var [draft,setDraft] = useState(null);
    var [document,setDocument] = useState(null);
    var [media,setMedia] = useState([]);
    var [busy,setBusy] = useState(false);
    var [error,setError] = useState('');
    var [status,setStatus] = useState('saved');
    var [selectedView,setSelectedView] = useState('edit');
    var [selectedId,setSelectedId] = useState(null);
    var [previewMode,setPreviewMode] = useState('desktop');
    var [draggedId,setDraggedId] = useState(null);
    var [dropId,setDropId] = useState(null);
    var [pageSlug,setPageSlug] = useState('');
    var editCounter = useRef(0);
    useEffect(function () {
      var active = true;
      (async function () {
        try {
          var results = await Promise.all([api('/landings/api/me'),api('/landings/api/csrf')]);
          var own = results[0], token = results[1];
          var current;
          try { current = await api('/landings/api/my/landing/draft'); }
          catch (failure) {
            if (failure.status !== 404) throw failure;
            current = await api('/landings/api/my/landing',{method:'POST'},token);
          }
          var files = await api('/landings/api/my/media');
          if (active) {setProfile(own);setCsrf(token);setDraft(current);setPageSlug(current.slug || '');setDocument(current.document);setMedia(files);setSelectedId(current.document.blocks.length ? current.document.blocks[0].id : null);}
        } catch (failure) {if (active) setError(humanError(failure));}
      })();
      return function () {active = false;};
    },[]);
    useEffect(function () {
      if (status !== 'dirty' && status !== 'error') return;
      function beforeUnload(event) {event.preventDefault();event.returnValue = '';}
      window.addEventListener('beforeunload',beforeUnload);
      return function () {window.removeEventListener('beforeunload',beforeUnload);};
    },[status]);
    function changeDocument(mutator) {
      editCounter.current += 1;
      setDocument(function (old) {var next = JSON.parse(JSON.stringify(old));mutator(next);return next;});
      setStatus('dirty');setError('');
    }
    function changeData(blockId,field,value) {changeDocument(function (next) {next.blocks.find(function (b) {return b.id === blockId;}).data[field] = value;});}
    function changeItem(blockId,itemId,field,value) {changeDocument(function (next) {var items = next.blocks.find(function (b) {return b.id === blockId;}).data.items;items.find(function (item) {return item.id === itemId;})[field] = value;});}
    function dropPosition(event,index) {
      var bounds = event.currentTarget.getBoundingClientRect();
      return index + (event.clientY >= bounds.top + bounds.height / 2 ? 1 : 0);
    }
    function dropBlock(event,index) {
      event.preventDefault();
      var from = document.blocks.findIndex(function (block) {return block.id === draggedId;});
      var slot = dropPosition(event,index);
      if (from >= 0) moveBlock(draggedId,document.blocks[slot > from ? slot-1 : slot].id);
      setDraggedId(null);setDropId(null);
    }
    function moveBlock(fromId,toId) {
      if (!fromId || fromId === toId) return;
      changeDocument(function (next) {
        var from = next.blocks.findIndex(function (b) {return b.id === fromId;});
        var to = next.blocks.findIndex(function (b) {return b.id === toId;});
        if (from < 0 || to < 0) return;
        var item = next.blocks.splice(from,1)[0];
        next.blocks.splice(to,0,item);
      });
    }
    function selectBlock(blockId) {
      setSelectedId(blockId);
      requestAnimationFrame(function () {
        window.document.getElementById('section-settings')?.scrollIntoView({block:'start',behavior:'smooth'});
      });
    }
    function duplicateBlock(block) {
      if (document.blocks.length >= 30) return;
      var copy = JSON.parse(JSON.stringify(block));
      copy.id = id();
      if (Array.isArray(copy.data.items)) copy.data.items.forEach(function (item) {item.id = id();});
      changeDocument(function (next) {var index = next.blocks.findIndex(function (b) {return b.id === block.id;});next.blocks.splice(index + 1,0,copy);});
      setSelectedId(copy.id);
    }
    function deleteBlock(block) {
      if (!window.confirm('Удалить блок «' + (block.data.title || labels[block.type]) + '»?')) return;
      var index = document.blocks.findIndex(function (b) {return b.id === block.id;});
      if (selectedId === block.id) setSelectedId((document.blocks[index + 1] || document.blocks[index - 1] || {}).id || null);
      changeDocument(function (next) {next.blocks = next.blocks.filter(function (b) {return b.id !== block.id;});});
    }
    function addItem(block) {
      var initial = {id:id()};
      if (block.type === 'services') initial.provisionType = 'ON_REQUEST';
      changeDocument(function (next) {var b = next.blocks.find(function (item) {return item.id === block.id;});if (!Array.isArray(b.data.items)) b.data.items = [];b.data.items.push(initial);});
    }
    async function upload(file, onSelected) {
      if (file.size > maxImageBytes) {setError('Изображение должно быть не больше 5 МБ.');return;}
      if (!['image/png','image/jpeg'].includes(file.type)) {setError('Можно загрузить PNG или JPEG.');return;}
      setBusy(true);setError('');
      try {var data = new FormData();data.append('file',file);var asset = await api('/landings/api/my/media',{method:'POST',body:data},csrf);setMedia(function (old) {return [asset].concat(old);});onSelected(asset.id);}
      catch (failure) {setError(humanError(failure));}
      finally {setBusy(false);}
    }
    async function save() {
      setBusy(true);setStatus('saving');setError('');
      var sentDocument = document;
      var sentCounter = editCounter.current;
      try {
        var saved = await api('/landings/api/my/landing/draft',{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({version:draft.version,document:sentDocument})},csrf);
        setDraft(saved);
        if (editCounter.current === sentCounter) {setDocument(saved.document);setStatus('saved');}
        else setStatus('dirty');
      } catch (failure) {setError(humanError(failure));setStatus('error');}
      finally {setBusy(false);}
    }
    async function publication(action) {
      setBusy(true);setError('');
      try {
        var result=await api('/landings/api/my/landing/'+action,{method:'POST',headers:{'Content-Type':'application/json'},body:action === 'publish' ? JSON.stringify({slug:pageSlug,version:draft.version}) : undefined},csrf);
        setDraft(function (old) {return Object.assign({},old,{published:result.published,slug:result.slug || old.slug});});
      } catch (failure) {setError(humanError(failure));} finally {setBusy(false);}
    }
    function renderMedia(block,label,field) {return h(MediaPicker,{label:label,value:block.data[field] || '',media:media,upload:upload,onChange:function (value) {changeData(block.id,field,value);}});}
    function renderField(block, descriptor, item) {
      var parts = descriptor.split(':'), field = parts[0], label = parts[1];
      var data = item || block.data;
      function update(value) {
        if (item) changeItem(block.id,item.id,field,value);
        else changeData(block.id,field,value);
      }
      var props = {key:field,label:label,value:data[field],onChange:update};
      if (/mediaId$/i.test(field)) return h(MediaPicker,Object.assign(props,{media:media,upload:upload}));
      if (field === 'provisionType') return h(SelectField,Object.assign(props,{
        value:data[field] || 'ON_REQUEST',options:options({ON_REQUEST:'По запросу',FREE:'Бесплатно',CERTIFICATE:'По сертификату',PAID:'Платно'})
      }));
      return h(Field,Object.assign(props,{
        multiline:['text','subtitle','description','mission','hours'].includes(field),
        type:field === 'price' ? 'number' : field.endsWith('Url') ? 'url' : 'text',min:field === 'price' ? '0' : undefined
      }));
    }
    function renderItems(block) {
      var group = groups[block.type], items = block.data.items || [];
      return h('div',{className:'collection'},
        items.map(function (item,index) {
          var descriptors = group.slice(1);
          if (item.provisionType === 'PAID') descriptors.push('price:Стоимость, ₽');
          return h('details',{className:'item-card',key:item.id},
            h('summary',null,item.title || item.name || item.caption || group[0] + ' ' + (index+1)),
            descriptors.map(function (field) {return renderField(block,field,item);}),
            Button('Удалить запись',function () {changeDocument(function (next) {
              var data = next.blocks.find(function (b) {return b.id === block.id;}).data;
              data.items = data.items.filter(function (entry) {return entry.id !== item.id;});
            });},'btn-danger btn-small'));
        }),
        Button('+ ' + group[0],function () {addItem(block);},'btn-outline',items.length >= 30));
    }
    function renderBlock(block) {
      function setting(key,label,values,fallback) {
        return h(SelectField,{label:label,value:block[key] || fallback,options:values,onChange:function (value) {
          changeDocument(function (next) {next.blocks.find(function (b) {return b.id === block.id;})[key]=value;});
        }});
      }
      return h('section',{className:'settings-card',id:'section-settings',key:block.id},
        h('div',{className:'settings-heading'},h('h2',null,labels[block.type]),h('span',{className:'pill'},block.visible ? 'Виден' : 'Скрыт')),
        h('div',{className:'block-body'},
          h('fieldset',{className:'layout-picker'},h('legend',null,'Композиция'),sections[block.type].slice(1).map(function (name,i) {
            var value='variant-'+(i+1);
            return h('label',{key:value},h('input',{type:'radio',name:'layout-'+block.id,value:value,checked:(block.layout || 'variant-1') === value,
              onChange:function () {changeDocument(function (next) {next.blocks.find(function (b) {return b.id === block.id;}).layout=value;});}}),
              h('span',{className:'layout-option'},h('i',{className:'wireframe wire-'+i,'aria-hidden':'true'},h('b'),h('b'),h('b')),name));
          })),
          h('div',{className:'field-row'},
            setting('background','Фон секции',options({white:'Белый',tint:'Оттенок темы',dark:'Тёмный',gradient:'Градиент',image:'Изображение'}),block.type === 'hero' ? 'gradient' : 'white'),
            setting('spacing','Вертикальные отступы',options({compact:'Компактные',normal:'Обычные',spacious:'Просторные'}),'normal')),
          block.background === 'image' && renderMedia(block,'Фон секции','backgroundMediaId'),
          ['title:Заголовок'].concat(fields[block.type] || []).map(function (field) {return renderField(block,field);}),
          groups[block.type] && renderItems(block)));
    }
    function blockRow(block,index) {
      var active = selectedId === block.id;
      return h('div',{className:'block-row' + (active ? ' selected' : '') + (!block.visible ? ' is-hidden' : '') + (dropId === index ? ' insert-above' : dropId === index + 1 && index === document.blocks.length - 1 ? ' insert-below' : '') + (draggedId === block.id ? ' dragging' : ''),key:block.id,
        onDragOver:function (event) {if (draggedId) {event.preventDefault();event.dataTransfer.dropEffect = 'move';setDropId(dropPosition(event,index));}},
        onDrop:function (event) {dropBlock(event,index);}},
        h('div',{className:'block-row-main'},
          h('span',{className:'drag-handle',draggable:true,title:'Перетащить блок',role:'img','aria-label':'Перетащить блок',onDragStart:function (event) {event.dataTransfer.effectAllowed = 'move';event.dataTransfer.setData('text/plain',block.id);setDraggedId(block.id);},onDragEnd:function () {setDraggedId(null);setDropId(null);}},'⋮⋮'),
          h('button',{type:'button',className:'block-select',onClick:function () {selectBlock(block.id);},'aria-pressed':active},
            h('span',{className:'block-number'},String(index + 1).padStart(2,'0')),
            h('span',{className:'block-title'},h('strong',null,block.data.title || labels[block.type]),h('small',null,labels[block.type] + (block.visible ? '' : ' · скрыт'))))),
        h('div',{className:'block-actions'},
          h('button',{type:'button',className:'action-icon',title:'Поднять блок','aria-label':'Поднять блок',disabled:index === 0,onClick:function () {moveBlock(block.id,document.blocks[index - 1].id);}},'↑'),
          h('button',{type:'button',className:'action-icon',title:'Опустить блок','aria-label':'Опустить блок',disabled:index === document.blocks.length - 1,onClick:function () {moveBlock(block.id,document.blocks[index + 1].id);}},'↓'),
          h('button',{type:'button',className:'action-text',onClick:function () {changeDocument(function (next) {var item = next.blocks.find(function (b) {return b.id === block.id;});item.visible = !item.visible;});}},block.visible ? 'Скрыть' : 'Показать'),
          h('button',{type:'button',className:'action-text',title:'Дублировать блок',disabled:document.blocks.length >= 30,onClick:function () {duplicateBlock(block);}},'Копия'),
          h('button',{type:'button',className:'action-text danger',onClick:function () {deleteBlock(block);}},'Удалить')));
    }
    if (!document) return h('div',{className:'loading'},h('h1',null,'Конструктор страницы'),h('p',null,error || 'Загружаем профиль и черновик…'),error && h('a',{href:'/landings/editor'},'Повторить'));
    var verified = profile && profile.verifiedProvider;
    var selectedBlock = document.blocks.find(function (block) {return block.id === selectedId;});
    return h('main',{className:'shell'},
      h('header',{className:'topbar'},h('a',{className:'brand',href:window.location.port === '8088' ? window.location.protocol + '//' + window.location.hostname + ':8086/cabinet/provider' : '/cabinet/provider'},h('span',{className:'brand-mark','aria-hidden':'true'},'✦'),h('span',null,'СОЦИАЛЬНЫЙ',h('br'),'НАВИГАТОР')),
        h('div',{className:'top-actions'},h('span',{className:'pill'},profile.providerType === 'SPECIALIST' ? 'Специалист' : 'Организация'),h('span',{className:'pill ' + (verified ? 'verified' : 'pending')},verified ? '✓ Верифицирован' : profile.verificationStatus === 'REJECTED' ? 'Верификация отклонена' : 'На проверке'),
          Button(busy ? 'Сохраняем…' : 'Сохранить черновик',save,'btn-primary',busy || status === 'saved'))),
      h('div',{className:'page-intro'},h('div',null,h('p',{className:'eyebrow'},'Личный кабинет / Конструктор'),h('h1',null,'Конструктор страницы')),
        h('div',{className:'status ' + status,'aria-live':'polite'},h('span',{className:'status-dot'}),status === 'saved' ? 'Черновик сохранён · версия ' + draft.version : status === 'saving' ? 'Сохраняем…' : status === 'error' ? 'Не удалось сохранить' : 'Есть несохранённые изменения')),
      error && h('div',{className:'alert',role:'alert'},error),
      h('div',{className:'mobile-tabs'},Button('Редактор',function () {setSelectedView('edit');},selectedView === 'edit' ? 'btn-primary' : 'btn-light'),Button('Предпросмотр',function () {setSelectedView('preview');},selectedView === 'preview' ? 'btn-primary' : 'btn-light'),
        h('div',{className:'device-switch','aria-label':'Размер предпросмотра'},
              h('button',{type:'button',className:previewMode === 'desktop' ? 'active' : '',onClick:function () {setPreviewMode('desktop');},'aria-pressed':previewMode === 'desktop',title:'Компьютер'},'▣ ',h('span',null,'Компьютер')),
              h('button',{type:'button',className:previewMode === 'mobile' ? 'active' : '',onClick:function () {setPreviewMode('mobile');},'aria-pressed':previewMode === 'mobile',title:'Телефон'},'▯ ',h('span',null,'Телефон')))),
      h('div',{className:'workspace ' + (selectedView === 'preview' ? 'preview-only' : '')},
        h('div',{className:'editor-column' + (selectedView === 'preview' ? ' mobile-hide' : '')},
          h('section',{className:'panel'},h('div',{className:'panel-head'},h('div',null,h('h2',null,'Оформление'),h('p',{className:'muted'},'Цветовая схема будущей страницы'))),
            h('div',{className:'theme-list'},Object.keys(themeNames).map(function (theme) {return h('button',{type:'button',key:theme,className:'theme-choice' + (document.theme === theme ? ' active' : ''),onClick:function () {changeDocument(function (next) {next.theme = theme;delete next.accent;});},'aria-pressed':document.theme === theme},h('span',{className:'theme-swatch',style:{'--swatch':themeColors[theme]}}),themeNames[theme]); })),
            h('div',{className:'field-row appearance-fields'},
              h(Field,{type:'color',label:'Акцент',value:document.accent || themeColors[document.theme],onChange:function (value) {changeDocument(function (next) {next.accent=value;});}}),
              h(SelectField,{label:'Углы карточек',value:document.radius || 'rounded',options:options({sharp:'Строгие',rounded:'Мягкие',pill:'Округлые'}),onChange:function (value) {changeDocument(function (next) {next.radius=value;});}}))),
          h('section',{className:'panel blocks-panel'},h('div',{className:'panel-head'},h('div',null,h('p',{className:'eyebrow'},'Структура'),h('h2',null,'Блоки страницы'),h('p',{className:'muted'},'Перетащите блок за ⋮⋮ или используйте стрелки')),
              h('span',{className:'count-badge'},document.blocks.length + ' / 30')),
            h('div',{className:'block-list',onDragLeave:function (event) {if (!event.currentTarget.contains(event.relatedTarget)) setDropId(null);},onDragOver:function (event) {if (draggedId) event.preventDefault();},onDrop:function (event) {if (event.target !== event.currentTarget || dropId == null) return;event.preventDefault();var from=document.blocks.findIndex(function (b) {return b.id === draggedId;});if (from >= 0) moveBlock(draggedId,document.blocks[dropId > from ? dropId-1 : dropId].id);setDraggedId(null);setDropId(null);}},document.blocks.length ? document.blocks.map(blockRow) : h('p',{className:'empty-blocks'},'Добавьте первый блок, чтобы начать.')),
            h('div',{className:'add-header'},h('h3',null,'Добавить блок'),h('span',{className:'muted'},'Выберите раздел')),
            h('div',{className:'add-grid'},Object.keys(labels).map(function (type) {return h('button',{key:type,type:'button',className:'add-block',disabled:document.blocks.length >= 30,onClick:function () {var block = makeBlock(type);changeDocument(function (next) {next.blocks.push(block);});selectBlock(block.id);}},h('span',null,'+'),labels[type]); }))),
          selectedBlock ? renderBlock(selectedBlock,document.blocks.indexOf(selectedBlock)) : h('section',{className:'settings-card empty-settings'},h('h2',null,'Выберите блок'),h('p',{className:'muted'},'Здесь появятся его настройки.')),
          h('section',{className:'panel'},h('h2',null,'Публикация'),h('span',{className:'pill'},draft.published ? 'Опубликовано' : 'Черновик'),h('p',{className:'help'},verified ? 'Сохраните изменения перед публикацией.' : 'Публикация доступна после подтверждения профиля.'),
            h(Field,{label:'Адрес страницы (латиница, цифры и дефис)',value:pageSlug,onChange:setPageSlug}),
            h('div',{className:'row-actions'},Button('Опубликовать',function () {publication('publish');},'btn-primary',!verified || busy || status !== 'saved'),draft.published && Button('Снять с публикации',function () {publication('unpublish');},'btn-outline',busy),draft.published && h('a',{href:'/pages/'+encodeURIComponent(draft.slug),target:'_blank',rel:'noopener noreferrer'},'Открыть страницу ↗')))),
        h('aside',{className:'preview-column' + (selectedView === 'edit' ? ' mobile-hide' : '')},
          h('div',{className:'preview-head'},h('div',null,h('p',{className:'eyebrow'},'Предпросмотр'),h('h2',null,'Вид страницы'),h('p',{className:'muted preview-caption'},'Изменения отображаются сразу'))),
          h('div',{className:'preview-stage ' + (previewMode === 'mobile' ? 'is-mobile' : 'is-desktop')},h('div',{className:'preview-browser'},h('div',{className:'browser-bar'},h('span',{className:'browser-dots'},'●  ●  ●'),h('span',{className:'browser-address'},'Ваша страница'),h('span',{className:'browser-live'},'● LIVE')),h(Preview,{document:document,csrf:csrf}))),
          h('p',{className:'footer-note'},'Предпросмотр виден только вам. Посетители увидят страницу после публикации.'))));
  }
  ReactDOM.createRoot(document.getElementById('landing-editor-root')).render(h(App));
})();
