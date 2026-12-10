package app

import (
	"context"
	"encoding/json"
	"fmt"
	"hash/fnv"
	"log/slog"
	"math/rand"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"time"
)

// 伴侣机器人的“平行世界”：稳定人设 -> 每日世界快照 -> 当前场景 -> 回复提示词。
// 所有内容都由 botId + 日期确定性生成，保证同一天内前后一致，且不额外调用模型。

type botWorldProfile struct {
	PersonaHash   string   `json:"personaHash"`
	Archetype     string   `json:"archetype"`
	Age           int      `json:"age"`
	Gender        string   `json:"gender"`
	City          string   `json:"city"`
	Identity      string   `json:"identity"`
	Occupation    string   `json:"occupation"`
	School        string   `json:"school"`
	Major         string   `json:"major"`
	Grade         string   `json:"grade"`
	Company       string   `json:"company"`
	Job           string   `json:"job"`
	Hometown      string   `json:"hometown"`
	Living        string   `json:"living"`
	Height        int      `json:"height"`
	Appearance    string   `json:"appearance"`
	Style         string   `json:"style"`
	Traits        []string `json:"traits"`
	Hobbies       []string `json:"hobbies"`
	Signature     string   `json:"signature"`
	WardrobeStyle string   `json:"wardrobeStyle"`
	WatchHabit    string   `json:"watchHabit"`
	GlassesHabit  string   `json:"glassesHabit"`
}

type botWorldOutfit struct {
	Top         string   `json:"top"`
	Bottom      string   `json:"bottom"`
	Shoes       string   `json:"shoes"`
	Outerwear   string   `json:"outerwear"`
	Accessories []string `json:"accessories"`
}

type botWorldEvent struct {
	Start         int    `json:"start"`
	End           int    `json:"end"`
	Kind          string `json:"kind"`
	Title         string `json:"title"`
	Place         string `json:"place"`
	Detail        string `json:"detail"`
	PhoneAccess   int    `json:"phoneAccess"`
	Interruptible bool   `json:"interruptible"`
	Shareable     bool   `json:"shareable"`
}

type botWorldMoment struct {
	At   int    `json:"at"`
	Text string `json:"text"`
}

type botWorldDay struct {
	BotID       string           `json:"botId"`
	Day         string           `json:"day"`
	Weather     string           `json:"weather"`
	Temperature int              `json:"temperature"`
	Outfit      botWorldOutfit   `json:"outfit"`
	Carry       []string         `json:"carry"`
	Mood        string           `json:"mood"`
	Energy      int              `json:"energy"`
	Events      []botWorldEvent  `json:"events"`
	Moments     []botWorldMoment `json:"moments"`
	Source      string           `json:"source"`
	// 聊天里临时改写的当前场景；只在该分钟之前生效。
	SceneActivity string `json:"sceneActivity,omitempty"`
	ScenePlace    string `json:"scenePlace,omitempty"`
	SceneDetail   string `json:"sceneDetail,omitempty"`
	SceneUntil    int    `json:"sceneUntil,omitempty"`
	ScenePhone    int    `json:"scenePhone,omitempty"`
}

type botWorldNow struct {
	Day          string         `json:"day"`
	Minute       int            `json:"minute"`
	TimeLabel    string         `json:"timeLabel"`
	Activity     string         `json:"activity"`
	Place        string         `json:"place"`
	Detail       string         `json:"detail"`
	StartedAt    int            `json:"startedAt"`
	EndsAt       int            `json:"endsAt"`
	RemainingMin int            `json:"remainingMin"`
	Progress     int            `json:"progress"`
	PhoneAccess  int            `json:"phoneAccess"`
	PhoneText    string         `json:"phoneText"`
	StatusText   string         `json:"statusText"`
	ShortStatus  string         `json:"shortStatus"`
	Sleeping     bool           `json:"sleeping"`
	Next         *botWorldEvent `json:"next,omitempty"`
}

type botWorldFact struct {
	Key   string `json:"key"`
	Value string `json:"value"`
	TTL   int    `json:"ttl"`
}

// botWorldPatch 是模型在聊天里被明确要求时，对当天世界的临时改写。
type botWorldPatch struct {
	OutfitTop       string   `json:"outfitTop"`
	OutfitBottom    string   `json:"outfitBottom"`
	OutfitShoes     string   `json:"outfitShoes"`
	OutfitOuterwear string   `json:"outfitOuterwear"`
	Accessories     []string `json:"accessories"`
	Carry           []string `json:"carry"`
	Mood            string   `json:"mood"`
	Activity        string   `json:"activity"`
	Place           string   `json:"place"`
	Detail          string   `json:"detail"`
	Minutes         int      `json:"minutes"`
	PhoneAccess     *int     `json:"phoneAccess"`
}

var (
	botAgePattern     = regexp.MustCompile(`(\d{2})\s*岁`)
	botSchoolPattern  = regexp.MustCompile(`([\p{Han}A-Za-z]{2,12}(?:大学|学院))`)
	botMajorPattern   = regexp.MustCompile(`([\p{Han}]{2,8}(?:专业|系))`)
	botGradePattern   = regexp.MustCompile(`(大[一二三四]|研[一二三]|博[一二三四])`)
	botCityPattern    = regexp.MustCompile(`(?:在|住在)([\p{Han}]{2,8})(?:市|读书|上学|上班|工作)`)
	botHomePattern    = regexp.MustCompile(`(?:老家在|家乡)([\p{Han}]{2,8})`)
	botCompanyPattern = regexp.MustCompile(`(?:在|就职于)([\p{Han}A-Za-z0-9]{2,16})(?:公司|上班|工作)`)
)

var botKnownCities = []string{
	"北京", "上海", "广州", "深圳", "杭州", "南京", "武汉", "成都", "重庆", "西安",
	"郑州", "长沙", "苏州", "天津", "青岛", "厦门", "合肥", "济南", "福州", "昆明",
	"南昌", "太原", "石家庄", "沈阳", "大连", "哈尔滨", "长春", "兰州", "贵阳", "南宁",
	"海口", "乌鲁木齐", "呼和浩特", "银川", "西宁", "拉萨",
}

func botPersonaHash(text string) string {
	h := fnv.New64a()
	_, _ = h.Write([]byte(text))
	return strconv.FormatUint(h.Sum64(), 16)
}

func botWorldSeed(parts ...string) int64 {
	h := fnv.New64a()
	for _, part := range parts {
		_, _ = h.Write([]byte(part))
		_, _ = h.Write([]byte{0})
	}
	return int64(h.Sum64())
}

func botWorldRNG(botID, day, salt string) *rand.Rand {
	return rand.New(rand.NewSource(botWorldSeed(botID, day, salt)))
}

func containsAny(text string, words ...string) bool {
	for _, word := range words {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

func firstMatch(pattern *regexp.Regexp, text string) string {
	m := pattern.FindStringSubmatch(text)
	if len(m) < 2 {
		return ""
	}
	return strings.TrimSpace(m[1])
}

func detectBotArchetype(persona string) string {
	switch {
	case containsAny(persona, "大学", "学院", "学生", "大一", "大二", "大三", "大四",
		"研一", "研二", "研三", "专业", "宿舍", "社团", "考试", "论文", "课程", "食堂"):
		return "student"
	case containsAny(persona, "程序员", "开发", "后端", "前端", "工程师", "代码", "加班",
		"产品经理", "测试", "运维", "互联网"):
		return "tech"
	case containsAny(persona, "咖啡", "奶茶", "店员", "收银", "服务员", "便利店", "面包店"):
		return "service"
	case containsAny(persona, "老师", "教师", "教授", "教书", "备课", "班主任"):
		return "teacher"
	case containsAny(persona, "医生", "护士", "医院", "规培", "临床", "门诊"):
		return "medical"
	case containsAny(persona, "设计", "画师", "摄影", "剪辑", "自由职业", "接单", "写稿", "自媒体", "博主"):
		return "creative"
	default:
		return "office"
	}
}

func detectCity(persona string) string {
	for _, city := range botKnownCities {
		if strings.Contains(persona, city) {
			return city
		}
	}
	if city := firstMatch(botCityPattern, persona); city != "" && !strings.Contains(city, "公司") && !strings.Contains(city, "大学") {
		return city
	}
	return "江城"
}

func pickStrings(r *rand.Rand, pool []string, n int) []string {
	if n <= 0 || len(pool) == 0 {
		return []string{}
	}
	cp := append([]string(nil), pool...)
	r.Shuffle(len(cp), func(i, j int) { cp[i], cp[j] = cp[j], cp[i] })
	if n > len(cp) {
		n = len(cp)
	}
	return cp[:n]
}

func buildBotWorldProfile(bot engineBot) botWorldProfile {
	persona := strings.TrimSpace(bot.Persona)
	archetype := botEffectiveArchetype(bot)
	r := botWorldRNG(bot.ID, "profile", persona)
	profile := botWorldProfile{
		PersonaHash:   botPersonaHash(persona),
		Archetype:     archetype,
		City:          detectCity(persona),
		Height:        168 + r.Intn(13),
		WatchHabit:    "sometimes",
		GlassesHabit:  "sometimes",
		WardrobeStyle: "舒服优先，基础款居多",
		Signature:     "日子慢慢过，饭要好好吃。",
	}
	if age := firstMatch(botAgePattern, persona); age != "" {
		if parsed, err := strconv.Atoi(age); err == nil && parsed >= 18 && parsed <= 60 {
			profile.Age = parsed
		}
	}
	if strings.Contains(persona, "女生") || strings.Contains(persona, "女孩") || strings.Contains(persona, "她是") || strings.Contains(persona, "我是女") {
		profile.Gender = "女"
		profile.Height = 158 + r.Intn(13)
	} else if strings.Contains(persona, "男生") || strings.Contains(persona, "男孩") || strings.Contains(persona, "他是") || strings.Contains(persona, "我是男") {
		profile.Gender = "男"
		profile.Height = 172 + r.Intn(14)
	}
	if school := firstMatch(botSchoolPattern, persona); school != "" {
		profile.School = school
	}
	if major := firstMatch(botMajorPattern, persona); major != "" {
		profile.Major = major
	}
	if grade := firstMatch(botGradePattern, persona); grade != "" {
		profile.Grade = grade
	}
	if home := firstMatch(botHomePattern, persona); home != "" {
		profile.Hometown = home
	}
	if company := firstMatch(botCompanyPattern, persona); company != "" {
		profile.Company = company
	}

	switch archetype {
	case "student":
		if profile.Age == 0 {
			profile.Age = 20 + r.Intn(4)
		}
		if profile.School == "" {
			profile.School = profile.City + "大学"
		}
		if profile.Major == "" {
			profile.Major = "新闻学"
		}
		if profile.Grade == "" {
			profile.Grade = "大三"
		}
		profile.Identity = "大学生"
		profile.Occupation = profile.Grade + "学生"
		profile.Living = "学校宿舍"
		profile.Job = ""
		profile.Appearance = pickStrings(r, []string{
			"短发，常戴细框眼镜，笑起来有点腼腆",
			"头发有点自然卷，穿衣服偏宽松",
			"平时背双肩包，走路很快，说话时会看着人",
			"皮肤很白，喜欢把袖子挽到手肘",
		}, 1)[0]
		profile.WardrobeStyle = "舒服优先，卫衣和牛仔裤居多"
		profile.WatchHabit = "sometimes"
		profile.GlassesHabit = "always"
		profile.Signature = "作业写不完，但饭不能不吃。"
		profile.Traits = []string{"慢热", "嘴硬心软", "偶尔犯懒"}
	case "tech":
		if profile.Age == 0 {
			profile.Age = 24 + r.Intn(6)
		}
		if profile.Company == "" {
			profile.Company = "一家做校园产品的互联网公司"
		}
		profile.Identity = "上班族"
		profile.Occupation = "后端开发"
		profile.Job = "后端开发"
		profile.Living = "公司附近租的单间"
		profile.Appearance = pickStrings(r, []string{
			"黑框眼镜，头发有点乱，常年双肩包",
			"瘦高，穿黑色卫衣，手腕上总戴着表",
			"寸头，笑起来有点憨，衣服基本都是深色",
		}, 1)[0]
		profile.WardrobeStyle = "黑白灰，T恤卫衣为主，舒服最重要"
		profile.WatchHabit = "always"
		profile.GlassesHabit = "always"
		profile.Signature = "代码能跑就行，人也是。"
		profile.Traits = []string{"理性", "有点社恐", "熟了之后话很多"}
	case "service":
		if profile.Age == 0 {
			profile.Age = 21 + r.Intn(6)
		}
		profile.Identity = "店员"
		profile.Occupation = "咖啡店店员"
		profile.Job = "咖啡店店员"
		profile.Living = "和别人合租"
		profile.Appearance = pickStrings(r, []string{
			"头发扎起来，围裙上总有一点咖啡渍",
			"笑起来很亲切，手臂上有一小块纹身",
			"短发，耳朵上戴着小银钉",
		}, 1)[0]
		profile.WardrobeStyle = "干净利落，下班后换宽松T恤"
		profile.WatchHabit = "never"
		profile.GlassesHabit = "sometimes"
		profile.Signature = "今天也要好好吃饭。"
		profile.Traits = []string{"会照顾人", "说话直接", "对熟客很好"}
	case "teacher":
		if profile.Age == 0 {
			profile.Age = 28 + r.Intn(10)
		}
		profile.Identity = "老师"
		profile.Occupation = "高中老师"
		profile.Job = "高中老师"
		profile.Living = "学校附近的小区"
		profile.Appearance = "戴眼镜，穿衬衫和长裙，说话不急不慢"
		profile.WardrobeStyle = "简单大方，衬衫和针织衫居多"
		profile.WatchHabit = "always"
		profile.GlassesHabit = "always"
		profile.Signature = "慢慢来，比较快。"
		profile.Traits = []string{"耐心", "有点操心", "生活规律"}
	case "medical":
		if profile.Age == 0 {
			profile.Age = 25 + r.Intn(8)
		}
		profile.Identity = "医护"
		profile.Occupation = "规培医生"
		profile.Job = "规培医生"
		profile.Living = "医院附近合租"
		profile.Appearance = "头发扎得很利落，眼下有一点黑眼圈"
		profile.WardrobeStyle = "方便活动，休息日基本穿运动装"
		profile.WatchHabit = "always"
		profile.GlassesHabit = "sometimes"
		profile.Signature = "下班了再说，先让我坐一会儿。"
		profile.Traits = []string{"能扛事", "说话简短", "休息时很宅"}
	case "creative":
		if profile.Age == 0 {
			profile.Age = 23 + r.Intn(7)
		}
		profile.Identity = "自由职业"
		profile.Occupation = "自由摄影师"
		profile.Job = "自由摄影师"
		profile.Living = "老城区租的工作室"
		profile.Appearance = pickStrings(r, []string{
			"头发稍长，常穿宽大的衬衫，手上戴着戒指",
			"喜欢戴鸭舌帽，脖子上挂着耳机",
			"衣服颜色很干净，包里总带着相机",
		}, 1)[0]
		profile.WardrobeStyle = "有点自己的搭配想法，偏爱低饱和色"
		profile.WatchHabit = "sometimes"
		profile.GlassesHabit = "sometimes"
		profile.Signature = "先拍下来，再想为什么。"
		profile.Traits = []string{"随性", "审美挑剔", "作息不太规律"}
	default:
		if profile.Age == 0 {
			profile.Age = 23 + r.Intn(7)
		}
		if profile.Company == "" {
			profile.Company = "一家本地公司"
		}
		profile.Identity = "上班族"
		profile.Occupation = "公司职员"
		profile.Job = "公司职员"
		profile.Living = "公司附近租的单间"
		profile.Appearance = "穿得干净利落，头发打理得很整齐"
		profile.WardrobeStyle = "通勤基础款，周末偏爱宽松"
		profile.WatchHabit = "always"
		profile.GlassesHabit = "sometimes"
		profile.Signature = "上班是为了下班。"
		profile.Traits = []string{"靠谱", "偶尔吐槽", "周末只想躺着"}
	}

	if profile.Hometown == "" {
		profile.Hometown = profile.City + "周边的小城"
	}
	if profile.School != "" && strings.HasPrefix(profile.Major, profile.School) {
		profile.Major = strings.TrimPrefix(profile.Major, profile.School)
	}
	profile.Hobbies = append([]string(nil), bot.Interests...)
	if len(profile.Hobbies) == 0 {
		profile.Hobbies = detectHobbies(persona)
	}
	if len(profile.Hobbies) > 5 {
		profile.Hobbies = profile.Hobbies[:5]
	}
	if strings.TrimSpace(bot.Tone) != "" {
		traits := splitLoose(bot.Tone)
		if len(traits) > 0 {
			profile.Traits = append(traits, profile.Traits...)
			if len(profile.Traits) > 4 {
				profile.Traits = profile.Traits[:4]
			}
		}
	}
	profile.Traits = dedupeStrings(profile.Traits)
	if profile.Style == "" {
		profile.Style = profile.WardrobeStyle
	}
	return profile
}

// botEffectiveArchetype 优先使用创建时手选的身份，没选才从 persona 猜。
func botEffectiveArchetype(bot engineBot) string {
	if archetype := normalizeBotArchetype(bot.Archetype); archetype != "" {
		return archetype
	}
	return detectBotArchetype(bot.Persona)
}

func dedupeStrings(values []string) []string {
	out := make([]string, 0, len(values))
	seen := map[string]bool{}
	for _, value := range values {
		value = strings.TrimSpace(value)
		if value == "" || seen[value] {
			continue
		}
		seen[value] = true
		out = append(out, value)
	}
	return out
}

func detectHobbies(persona string) []string {
	out := []string{}
	add := func(word, hobby string) {
		if strings.Contains(persona, word) && !containsAny(strings.Join(out, ","), hobby) {
			out = append(out, hobby)
		}
	}
	add("摄影", "摄影")
	add("相机", "摄影")
	add("篮球", "打篮球")
	add("球", "打球")
	add("音乐", "听歌")
	add("歌", "听歌")
	add("电影", "看电影")
	add("剧", "追剧")
	add("游戏", "打游戏")
	add("做饭", "做饭")
	add("美食", "找好吃的")
	add("看书", "看书")
	add("阅读", "看书")
	add("咖啡", "喝咖啡")
	add("跑步", "跑步")
	add("健身", "健身")
	add("旅行", "旅行")
	if len(out) == 0 {
		out = []string{"刷手机", "散步"}
	}
	return out
}

func splitLoose(text string) []string {
	fields := strings.FieldsFunc(text, func(r rune) bool {
		return r == '，' || r == ',' || r == '、' || r == '/' || r == ' '
	})
	out := []string{}
	for _, field := range fields {
		field = strings.TrimSpace(field)
		if field != "" {
			out = append(out, truncate(field, 8))
		}
	}
	return out
}

func decodeBotWorld(raw []byte, out any) {
	if len(raw) == 0 || string(raw) == "null" {
		return
	}
	_ = json.Unmarshal(raw, out)
}

func (a *App) ensureBotWorldProfile(ctx context.Context, bot engineBot) (botWorldProfile, error) {
	var raw []byte
	err := a.db.QueryRow(ctx, `SELECT world_profile FROM bots WHERE id = $1`, bot.ID).Scan(&raw)
	if err == nil {
		var profile botWorldProfile
		decodeBotWorld(raw, &profile)
		if profile.Archetype != "" && profile.Archetype == botEffectiveArchetype(bot) &&
			profile.PersonaHash == botPersonaHash(bot.Persona) {
			return profile, nil
		}
	}
	profile := buildBotWorldProfile(bot)
	_, err = a.db.Exec(ctx, `
		UPDATE bots SET world_profile = $2, world_version = world_version + 1, updated_at = $3
		WHERE id = $1
	`, bot.ID, mustJSON(profile), nowMillis())
	if err != nil {
		return profile, err
	}
	return profile, nil
}

func (a *App) loadBotWorldDay(ctx context.Context, botID, day string) (botWorldDay, bool) {
	var out botWorldDay
	var outfit, carry, events, moments []byte
	err := a.db.QueryRow(ctx, `
		SELECT day, weather, temperature, outfit, carry, mood, energy, events, moments, source,
		       scene_activity, scene_place, scene_detail, scene_until, scene_phone
		FROM bot_world_days WHERE bot_id = $1 AND day = $2
	`, botID, day).Scan(
		&out.Day, &out.Weather, &out.Temperature, &outfit, &carry,
		&out.Mood, &out.Energy, &events, &moments, &out.Source,
		&out.SceneActivity, &out.ScenePlace, &out.SceneDetail, &out.SceneUntil, &out.ScenePhone,
	)
	if err != nil {
		return botWorldDay{}, false
	}
	out.BotID = botID
	decodeBotWorld(outfit, &out.Outfit)
	decodeBotWorld(carry, &out.Carry)
	decodeBotWorld(events, &out.Events)
	decodeBotWorld(moments, &out.Moments)
	if out.Carry == nil {
		out.Carry = []string{}
	}
	if out.Events == nil {
		out.Events = []botWorldEvent{}
	}
	if out.Moments == nil {
		out.Moments = []botWorldMoment{}
	}
	return out, true
}

func (a *App) ensureBotWorldDay(ctx context.Context, bot engineBot) (botWorldDay, error) {
	now := time.Now().In(botZone)
	day := now.Format("2006-01-02")
	if cached, ok := a.loadBotWorldDay(ctx, bot.ID, day); ok {
		return cached, nil
	}
	profile, err := a.ensureBotWorldProfile(ctx, bot)
	if err != nil {
		return botWorldDay{}, err
	}
	world := buildBotWorldDay(bot, profile, day, now)
	nowMs := nowMillis()
	_, err = a.db.Exec(ctx, `
		INSERT INTO bot_world_days
			(bot_id, day, weather, temperature, outfit, carry, mood, energy, events, moments, source, created_at, updated_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$12)
		ON CONFLICT (bot_id, day) DO NOTHING
	`, bot.ID, day, world.Weather, world.Temperature, mustJSON(world.Outfit), mustJSON(world.Carry),
		world.Mood, world.Energy, mustJSON(world.Events), mustJSON(world.Moments), world.Source, nowMs)
	if err != nil {
		return world, err
	}
	if saved, ok := a.loadBotWorldDay(ctx, bot.ID, day); ok {
		return saved, nil
	}
	return world, nil
}

func buildBotWorldDay(bot engineBot, profile botWorldProfile, day string, now time.Time) botWorldDay {
	r := botWorldRNG(bot.ID, day, "day")
	weather, temp := pickBotWeather(r, now.Month())
	wakeAt := bot.WakeAt
	if wakeAt <= 0 {
		wakeAt = 480
	}
	sleepAt := bot.SleepAt
	if sleepAt <= 0 {
		sleepAt = 1410
	}
	weekend := now.Weekday() == time.Saturday || now.Weekday() == time.Sunday
	events := buildBotEvents(r, profile.Archetype, weekend, wakeAt, sleepAt)
	events = normalizeBotDayEvents(events, wakeAt, sleepAt)
	outfit := buildBotOutfit(r, profile, temp, weather)
	carry := buildBotCarry(r, profile, weather, temp)
	moments := buildBotMoments(r, events, wakeAt, sleepAt)
	mood, energy := buildBotMood(r, weather, profile)
	return botWorldDay{
		BotID: bot.ID, Day: day, Weather: weather, Temperature: temp,
		Outfit: outfit, Carry: carry, Mood: mood, Energy: energy,
		Events: events, Moments: moments, Source: "generated",
	}
}

func pickBotWeather(r *rand.Rand, month time.Month) (string, int) {
	type weatherRange struct {
		text string
		min  int
		max  int
	}
	winter := []weatherRange{{"晴", 2, 10}, {"多云", 1, 9}, {"阴", 0, 7}, {"小雨", 3, 8}, {"小雪", -3, 3}}
	spring := []weatherRange{{"晴", 12, 24}, {"多云", 10, 22}, {"小雨", 11, 20}, {"阴", 9, 18}}
	summer := []weatherRange{{"晴", 24, 35}, {"多云", 23, 33}, {"雷阵雨", 22, 30}, {"阴", 22, 29}}
	autumn := []weatherRange{{"晴", 13, 25}, {"多云", 11, 23}, {"小雨", 10, 19}, {"阴", 9, 18}}
	pool := autumn
	switch month {
	case time.December, time.January, time.February:
		pool = winter
	case time.March, time.April, time.May:
		pool = spring
	case time.June, time.July, time.August:
		pool = summer
	}
	choice := pool[r.Intn(len(pool))]
	return choice.text, choice.min + r.Intn(choice.max-choice.min+1)
}

func buildBotOutfit(r *rand.Rand, profile botWorldProfile, temp int, weather string) botWorldOutfit {
	cold := temp <= 8
	chilly := temp <= 15
	hot := temp >= 26
	tops := []string{"白色短袖T恤", "浅灰连帽卫衣", "米白色针织开衫", "黑色长袖打底", "浅蓝条纹衬衫"}
	if cold {
		tops = []string{"奶咖色厚毛衣", "黑色高领打底", "深灰加绒卫衣", "米白针织开衫"}
	} else if chilly {
		tops = []string{"浅灰连帽卫衣", "米白色针织开衫", "黑色长袖打底", "奶咖色毛衣"}
	} else if hot {
		tops = []string{"白色短袖T恤", "浅蓝短袖衬衫", "灰色短袖", "黑色背心外搭薄衬衫"}
	}
	bottoms := []string{"深蓝直筒牛仔裤", "黑色休闲裤", "浅灰运动裤", "卡其工装裤"}
	shoes := []string{"白色帆布鞋", "黑色运动鞋", "棕色乐福鞋"}
	outer := ""
	if temp <= 12 {
		outer = []string{"黑色羽绒服", "驼色大衣", "深灰棉服"}[r.Intn(3)]
	} else if temp <= 18 {
		outer = []string{"浅卡其风衣", "牛仔外套", "灰色薄夹克"}[r.Intn(3)]
	}
	accessories := []string{}
	switch profile.WatchHabit {
	case "always":
		accessories = append(accessories, []string{"左手银色手表", "黑色运动手表", "复古皮带表"}[r.Intn(3)])
	case "sometimes":
		if r.Intn(100) < 55 {
			accessories = append(accessories, []string{"左手银色手表", "黑色运动手表"}[r.Intn(2)])
		}
	}
	if profile.GlassesHabit == "always" || (profile.GlassesHabit == "sometimes" && r.Intn(100) < 45) {
		accessories = append(accessories, []string{"黑色细框眼镜", "银色圆框眼镜"}[r.Intn(2)])
	}
	if r.Intn(100) < 40 {
		accessories = append(accessories, "白色无线耳机")
	}
	if temp <= 6 {
		accessories = append(accessories, "深灰围巾")
	}
	if strings.Contains(weather, "雨") {
		accessories = append(accessories, "手里拿着折叠伞")
	}
	return botWorldOutfit{
		Top: tops[r.Intn(len(tops))], Bottom: bottoms[r.Intn(len(bottoms))],
		Shoes: shoes[r.Intn(len(shoes))], Outerwear: outer, Accessories: accessories,
	}
}

func buildBotCarry(r *rand.Rand, profile botWorldProfile, weather string, temp int) []string {
	carry := []string{"手机", "钥匙"}
	switch profile.Archetype {
	case "student":
		carry = append(carry, "校园卡", "双肩包", "笔记本电脑")
	case "tech":
		carry = append(carry, "工牌", "双肩包", "笔记本电脑", "充电宝")
	case "service":
		carry = append(carry, "员工卡", "水杯")
	case "teacher":
		carry = append(carry, "教师卡", "帆布包", "保温杯")
	case "medical":
		carry = append(carry, "工牌", "水杯")
	case "creative":
		carry = append(carry, "相机", "充电宝")
	default:
		carry = append(carry, "工牌", "通勤包", "充电宝")
	}
	if strings.Contains(weather, "雨") || strings.Contains(weather, "雪") {
		carry = append(carry, "雨伞")
	}
	if temp <= 8 {
		carry = append(carry, "纸巾")
	}
	if len(carry) > 7 {
		carry = carry[:7]
	}
	return carry
}

func buildBotMood(r *rand.Rand, weather string, profile botWorldProfile) (string, int) {
	moods := []string{"还行", "有点困", "挺放松", "心情不错", "有点烦", "没什么精神"}
	energy := 52 + r.Intn(36)
	mood := moods[r.Intn(len(moods))]
	if strings.Contains(weather, "雨") || strings.Contains(weather, "雪") {
		energy -= 8
		if r.Intn(100) < 45 {
			mood = "被天气弄得有点懒"
		}
	}
	if energy < 0 {
		energy = 20
	}
	return mood, energy
}

func botEv(start, end int, kind, title, place, detail string, phone int, interruptible, shareable bool) botWorldEvent {
	return botWorldEvent{
		Start: start, End: end, Kind: kind, Title: title, Place: place,
		Detail: detail, PhoneAccess: phone, Interruptible: interruptible, Shareable: shareable,
	}
}

func buildBotEvents(r *rand.Rand, archetype string, weekend bool, wakeAt, sleepAt int) []botWorldEvent {
	switch archetype {
	case "student":
		if weekend {
			return []botWorldEvent{
				botEv(540, 600, "wake", "起床洗漱", "宿舍", "睡到自然醒，头发还乱着", 2, true, false),
				botEv(600, 660, "chore", "洗衣服、收拾宿舍", "宿舍", "攒了一周的衣服终于洗了", 2, true, false),
				botEv(660, 720, "meal", "去食堂吃午饭", "学校食堂", "点了常吃的窗口", 2, true, true),
				botEv(780, 960, "hobby", "出门走走、拍照", "学校附近", "背着相机随便逛逛", 2, true, true),
				botEv(1020, 1080, "meal", "晚饭", "学校食堂", "吃得很简单", 2, true, false),
				botEv(1080, 1260, "leisure", "看电影、打游戏", "宿舍", "周末不想动脑子", 3, true, true),
				botEv(1260, 1380, "leisure", "刷手机、看书", "宿舍", "躺着刷了会儿手机", 3, true, false),
			}
		}
		return []botWorldEvent{
			botEv(480, 510, "wake", "起床洗漱", "宿舍", "闹钟响了两遍才起", 1, false, false),
			botEv(510, 540, "meal", "早饭", "学校食堂", "买了豆浆和包子", 2, true, false),
			botEv(540, 570, "commute", "去教学楼", "路上", "边走边看消息", 2, true, false),
			botEv(570, 690, "class", "上课", "文科楼", "老师讲得有点快", 1, false, false),
			botEv(690, 710, "break", "课间", "教学楼走廊", "出来接杯热水", 3, true, true),
			botEv(710, 830, "class", "上课", "文科楼", "记了半页笔记", 1, false, false),
			botEv(830, 890, "meal", "午饭", "学校食堂", "食堂今天人挺多", 2, true, true),
			botEv(890, 950, "rest", "午休", "宿舍", "躺了一会儿，没睡熟", 0, false, false),
			botEv(960, 1140, "study", "图书馆赶论文", "图书馆三楼", "手机调了静音", 1, false, false),
			botEv(1140, 1180, "meal", "晚饭", "学校食堂", "随便吃了点", 2, true, false),
			botEv(1200, 1260, "club", "社团活动", "学生活动中心", "开了个短会", 2, true, true),
			botEv(1260, 1320, "commute", "回宿舍", "路上", "和室友一起走回去", 2, true, false),
			botEv(1320, 1410, "leisure", "洗澡、刷手机", "宿舍", "瘫在床上不想动", 3, true, true),
		}
	case "tech":
		if weekend {
			return []botWorldEvent{
				botEv(600, 660, "wake", "睡到自然醒", "家", "周末终于不用早起", 2, true, false),
				botEv(660, 720, "meal", "早午饭", "家附近", "下楼吃了碗面", 2, true, true),
				botEv(780, 960, "hobby", "出门走走", "附近公园", "天气好就多走了两圈", 2, true, true),
				botEv(1020, 1080, "meal", "晚饭", "家", "点了外卖", 2, true, false),
				botEv(1080, 1320, "leisure", "打游戏、看电影", "家", "难得没有消息打扰", 3, true, true),
			}
		}
		return []botWorldEvent{
			botEv(460, 490, "wake", "起床洗漱", "家", "洗了把脸才清醒", 1, false, false),
			botEv(490, 520, "meal", "早饭", "家", "随便吃了点", 2, true, false),
			botEv(520, 570, "commute", "通勤", "地铁上", "戴着耳机站着", 2, true, false),
			botEv(570, 720, "work", "写代码、开站会", "公司", "需求又改了一版", 1, false, false),
			botEv(720, 780, "meal", "午饭", "公司附近", "和同事一起吃的", 2, true, true),
			botEv(810, 1110, "work", "写代码、联调", "公司", "被一个 bug 卡了很久", 1, false, false),
			botEv(1110, 1170, "commute", "下班回家", "地铁上", "晚高峰人很多", 2, true, false),
			botEv(1170, 1230, "meal", "晚饭", "家", "简单煮了点东西", 2, true, false),
			botEv(1230, 1320, "exercise", "下楼走走", "小区", "坐了一天，腰有点酸", 2, true, true),
			botEv(1320, 1410, "leisure", "洗澡、刷手机", "家", "终于有自己的时间", 3, true, false),
		}
	case "service":
		morningShift := r.Intn(2) == 0
		if morningShift {
			return []botWorldEvent{
				botEv(420, 450, "wake", "起床洗漱", "合租房", "赶早班，动作很快", 1, false, false),
				botEv(450, 480, "commute", "去店里", "路上", "买了杯豆浆", 2, true, false),
				botEv(480, 720, "work", "在店里上班", "咖啡店", "早高峰一直在出杯", 1, false, false),
				botEv(720, 760, "meal", "员工餐", "店里", "站着匆匆吃完", 2, true, false),
				botEv(760, 960, "work", "在店里上班", "咖啡店", "下午人少一点", 1, false, false),
				botEv(960, 1020, "commute", "下班回家", "路上", "摘了围裙，轻松不少", 2, true, true),
				botEv(1020, 1080, "meal", "晚饭", "合租房", "自己煮了面", 2, true, false),
				botEv(1080, 1320, "leisure", "追剧、刷手机", "合租房", "腿有点站酸了", 3, true, true),
			}
		}
		return []botWorldEvent{
			botEv(540, 570, "wake", "起床洗漱", "合租房", "今天上晚班，不着急", 2, true, false),
			botEv(600, 660, "meal", "午饭", "合租房附近", "吃了碗馄饨", 2, true, false),
			botEv(660, 720, "commute", "去店里", "路上", "提前到了十分钟", 2, true, false),
			botEv(720, 1020, "work", "在店里上班", "咖啡店", "下午客人一直没断", 1, false, false),
			botEv(1020, 1050, "break", "店里休息", "后厨", "靠墙站了会儿", 2, true, false),
			botEv(1050, 1260, "work", "在店里上班", "咖啡店", "开始收拾准备打烊", 1, false, false),
			botEv(1260, 1320, "commute", "下班回家", "路上", "夜风挺凉", 2, true, true),
			botEv(1320, 1380, "meal", "夜宵", "合租房", "随便吃了点", 2, true, false),
		}
	case "teacher":
		return []botWorldEvent{
			botEv(420, 450, "wake", "起床洗漱", "家", "起得比学生早", 1, false, false),
			botEv(450, 480, "commute", "去学校", "路上", "顺路买了早饭", 2, true, false),
			botEv(480, 720, "work", "上课", "教学楼", "上午两节课", 1, false, false),
			botEv(720, 780, "meal", "午饭", "学校食堂", "和同事一起吃的", 2, true, true),
			botEv(780, 840, "rest", "办公室休息", "办公室", "批了几本作业", 2, true, false),
			botEv(840, 1020, "work", "备课、批作业", "办公室", "作业堆了一桌", 1, false, false),
			botEv(1020, 1080, "meal", "晚饭", "家", "简单炒了两个菜", 2, true, false),
			botEv(1080, 1260, "work", "备课", "家", "把明天的课件改完", 1, false, false),
			botEv(1260, 1350, "leisure", "看会儿书", "家", "终于安静下来", 3, true, false),
		}
	case "medical":
		return []botWorldEvent{
			botEv(420, 450, "wake", "起床洗漱", "合租房", "天还没亮", 1, false, false),
			botEv(450, 480, "commute", "去医院", "路上", "买了杯豆浆", 2, true, false),
			botEv(480, 720, "work", "查房、写病历", "医院", "一上午没坐下", 1, false, false),
			botEv(720, 780, "meal", "午饭", "医院食堂", "吃得很赶", 2, true, false),
			botEv(780, 1020, "work", "门诊、处理医嘱", "医院", "走廊里一直有人", 1, false, false),
			botEv(1020, 1080, "commute", "下班回家", "路上", "整个人有点发空", 2, true, true),
			botEv(1080, 1140, "meal", "晚饭", "合租房", "随便煮了点", 2, true, false),
			botEv(1140, 1260, "rest", "躺着不想动", "合租房", "腿都站麻了", 2, true, false),
		}
	case "creative":
		return []botWorldEvent{
			botEv(570, 600, "wake", "起床", "工作室", "昨晚修图修到很晚", 2, true, false),
			botEv(600, 660, "meal", "咖啡、早饭", "工作室", "手冲了一杯咖啡", 3, true, true),
			botEv(660, 720, "work", "整理拍摄计划", "工作室", "把今天的清单排了一遍", 2, true, false),
			botEv(720, 780, "meal", "午饭", "工作室附近", "吃了家小馆子", 2, true, false),
			botEv(780, 1080, "work", "拍摄、修图", "工作室", "相机和电脑来回切", 1, false, false),
			botEv(1080, 1140, "meal", "晚饭", "工作室附近", "随便吃了点", 2, true, false),
			botEv(1140, 1320, "work", "修图、剪片", "工作室", "眼睛有点花", 1, false, false),
			botEv(1320, 1410, "leisure", "听歌、发呆", "工作室", "不想再碰电脑了", 3, true, false),
		}
	default:
		return []botWorldEvent{
			botEv(450, 480, "wake", "起床洗漱", "家", "闹钟响了两遍", 1, false, false),
			botEv(480, 510, "meal", "早饭", "家", "随便吃了点", 2, true, false),
			botEv(510, 540, "commute", "通勤", "地铁上", "人挺多", 2, true, false),
			botEv(540, 720, "work", "上班", "公司", "上午处理了一堆事", 1, false, false),
			botEv(720, 780, "meal", "午饭", "公司附近", "和同事一起", 2, true, true),
			botEv(810, 1080, "work", "上班", "公司", "下午开会开得有点久", 1, false, false),
			botEv(1080, 1140, "commute", "下班回家", "路上", "只想快点到家", 2, true, true),
			botEv(1140, 1200, "meal", "晚饭", "家", "简单吃了点", 2, true, false),
			botEv(1200, 1350, "leisure", "刷手机、看剧", "家", "终于安静下来", 3, true, true),
		}
	}
}

func normalizeBotDayEvents(events []botWorldEvent, wakeAt, sleepAt int) []botWorldEvent {
	out := make([]botWorldEvent, 0, len(events)+1)
	for _, event := range events {
		if event.Kind == "sleep" || event.End <= wakeAt || event.Start >= sleepAt {
			continue
		}
		if event.Start < wakeAt {
			event.Start = wakeAt
		}
		if event.End > sleepAt {
			event.End = sleepAt
		}
		if event.End <= event.Start {
			continue
		}
		out = append(out, event)
	}
	out = append(out, botEv(sleepAt, wakeAt, "sleep", "睡觉", "家", "已经睡着了", 0, false, false))
	sort.SliceStable(out, func(i, j int) bool { return out[i].Start < out[j].Start })
	return out
}

func buildBotMoments(r *rand.Rand, events []botWorldEvent, wakeAt, sleepAt int) []botWorldMoment {
	texts := []string{
		"课间去便利店买了瓶水",
		"路上碰到熟人，聊了两句",
		"刷到一条挺好笑的视频",
		"外面风挺大，窗户一直响",
		"接水的时候排了会儿队",
		"路过食堂闻到饭香，突然饿了",
		"手机只剩百分之二十的电",
		"把昨天没看完的剧补了一集",
	}
	r.Shuffle(len(texts), func(i, j int) { texts[i], texts[j] = texts[j], texts[i] })
	span := sleepAt - wakeAt
	if span <= 120 {
		span = 720
	}
	out := []botWorldMoment{}
	for i := 0; i < 6 && i < len(texts); i++ {
		at := wakeAt + 30 + r.Intn(span-60)
		out = append(out, botWorldMoment{At: at, Text: texts[i]})
	}
	sort.SliceStable(out, func(i, j int) bool { return out[i].At < out[j].At })
	return out
}

func botEventContains(event botWorldEvent, minute int) bool {
	if event.Start == event.End {
		return false
	}
	if event.Start < event.End {
		return minute >= event.Start && minute < event.End
	}
	return minute >= event.Start || minute < event.End
}

func botEventDuration(event botWorldEvent) int {
	if event.Start < event.End {
		return event.End - event.Start
	}
	return 1440 - event.Start + event.End
}

func botPhoneText(access int) string {
	switch access {
	case 0:
		return "手机不在手边"
	case 1:
		return "手机静音，偶尔看一眼"
	case 3:
		return "很闲，随时能回"
	default:
		return "手机在旁边，正常回"
	}
}

func resolveBotWorldNow(day botWorldDay, now time.Time) botWorldNow {
	minute := now.Hour()*60 + now.Minute()
	state := botWorldNow{
		Day: day.Day, Minute: minute, TimeLabel: now.Format("15:04"),
		Activity: "在住处休息", Place: "住处", Detail: "没什么事，随便待着",
		PhoneAccess: 2, PhoneText: botPhoneText(2),
	}
	var current *botWorldEvent
	for i := range day.Events {
		if botEventContains(day.Events[i], minute) {
			current = &day.Events[i]
			break
		}
	}
	if current != nil {
		duration := botEventDuration(*current)
		elapsed := minute - current.Start
		if current.End < current.Start && minute < current.End {
			elapsed = 1440 - current.Start + minute
		}
		if duration > 0 {
			state.Progress = elapsed * 100 / duration
			if state.Progress < 0 {
				state.Progress = 0
			}
			if state.Progress > 100 {
				state.Progress = 100
			}
			state.RemainingMin = duration - elapsed
		}
		state.Activity = current.Title
		state.Place = current.Place
		state.Detail = current.Detail
		state.StartedAt = current.Start
		state.EndsAt = current.End
		state.PhoneAccess = current.PhoneAccess
		state.PhoneText = botPhoneText(current.PhoneAccess)
		state.Sleeping = current.Kind == "sleep"
		if state.Sleeping {
			state.Activity = "睡着了"
			state.Place = "家"
			state.Detail = "这个点已经睡下了"
		}
	}
	if day.SceneActivity != "" && day.SceneUntil > minute {
		state.Activity = day.SceneActivity
		if day.ScenePlace != "" {
			state.Place = day.ScenePlace
		}
		if day.SceneDetail != "" {
			state.Detail = day.SceneDetail
		}
		state.Sleeping = false
		phone := day.ScenePhone
		if phone < 0 || phone > 3 {
			phone = 2
		}
		state.PhoneAccess = phone
		state.PhoneText = botPhoneText(phone)
		state.StartedAt = minute
		state.EndsAt = day.SceneUntil
		state.RemainingMin = day.SceneUntil - minute
		state.Progress = 0
	}
	// 下一个事件：当天还没开始的第一个；都过完了就指向明天的第一个。
	for i := range day.Events {
		if day.Events[i].Start > minute && day.Events[i].Kind != "sleep" {
			next := day.Events[i]
			state.Next = &next
			break
		}
	}
	if state.Next == nil && len(day.Events) > 0 {
		for i := range day.Events {
			if day.Events[i].Kind != "sleep" {
				next := day.Events[i]
				state.Next = &next
				break
			}
		}
	}
	state.ShortStatus = state.Activity
	if state.Sleeping {
		state.StatusText = "睡着了"
	} else if state.RemainingMin > 0 {
		state.StatusText = fmt.Sprintf("%s · 还有 %d 分钟", state.Activity, state.RemainingMin)
	} else {
		state.StatusText = state.Activity
	}
	return state
}

// applyBotWorldPatch 把聊天里明确要求的世界改动写进当天快照，立刻对后续回复生效。
func (a *App) applyBotWorldPatch(ctx context.Context, bot engineBot, patch *botWorldPatch) bool {
	if patch == nil {
		return false
	}
	world, err := a.ensureBotWorldDay(ctx, bot)
	if err != nil {
		return false
	}
	changed := false
	if v := truncate(strings.TrimSpace(patch.OutfitTop), 40); v != "" {
		world.Outfit.Top = v
		changed = true
	}
	if v := truncate(strings.TrimSpace(patch.OutfitBottom), 40); v != "" {
		world.Outfit.Bottom = v
		changed = true
	}
	if v := truncate(strings.TrimSpace(patch.OutfitShoes), 40); v != "" {
		world.Outfit.Shoes = v
		changed = true
	}
	if v := truncate(strings.TrimSpace(patch.OutfitOuterwear), 40); v != "" {
		world.Outfit.Outerwear = v
		changed = true
	}
	if patch.Accessories != nil {
		items := []string{}
		for _, item := range patch.Accessories {
			if v := truncate(strings.TrimSpace(item), 20); v != "" {
				items = append(items, v)
			}
			if len(items) >= 5 {
				break
			}
		}
		world.Outfit.Accessories = items
		changed = true
	}
	if patch.Carry != nil {
		items := []string{}
		for _, item := range patch.Carry {
			if v := truncate(strings.TrimSpace(item), 24); v != "" {
				items = append(items, v)
			}
			if len(items) >= 8 {
				break
			}
		}
		world.Carry = items
		changed = true
	}
	if v := truncate(strings.TrimSpace(patch.Mood), 20); v != "" {
		world.Mood = v
		changed = true
	}
	if v := truncate(strings.TrimSpace(patch.Activity), 40); v != "" {
		now := time.Now().In(botZone)
		minutes := patch.Minutes
		if minutes <= 0 {
			minutes = 120
		}
		if minutes < 20 {
			minutes = 20
		}
		if minutes > 480 {
			minutes = 480
		}
		until := now.Hour()*60 + now.Minute() + minutes
		if until > 1439 {
			until = 1439
		}
		world.SceneActivity = v
		world.ScenePlace = truncate(strings.TrimSpace(patch.Place), 40)
		world.SceneDetail = truncate(strings.TrimSpace(patch.Detail), 80)
		world.SceneUntil = until
		phone := 2
		if patch.PhoneAccess != nil && *patch.PhoneAccess >= 0 && *patch.PhoneAccess <= 3 {
			phone = *patch.PhoneAccess
		}
		world.ScenePhone = phone
		changed = true
	}
	if !changed {
		return false
	}
	_, err = a.db.Exec(ctx, `
		UPDATE bot_world_days SET outfit = $3, carry = $4, mood = $5,
			scene_activity = $6, scene_place = $7, scene_detail = $8,
			scene_until = $9, scene_phone = $10, updated_at = $11
		WHERE bot_id = $1 AND day = $2
	`, bot.ID, world.Day, mustJSON(world.Outfit), mustJSON(world.Carry), world.Mood,
		world.SceneActivity, world.ScenePlace, world.SceneDetail,
		world.SceneUntil, world.ScenePhone, nowMillis())
	return err == nil
}

// botWorldEditIntent 判断这句话是不是在要求机器人改变外形或当前场景。
func botWorldEditIntent(text string) bool {
	text = strings.TrimSpace(text)
	for _, word := range []string{
		"换件", "换衣服", "换套", "换一身", "换双", "穿那件", "穿这件", "穿件", "穿上",
		"把外套", "外套换", "换成", "改成", "脱下", "戴上", "带个", "拿个",
		"你去", "你现在去", "去买", "去拿", "下楼", "上楼", "回宿舍", "回家",
		"去趟", "买杯", "买瓶", "出门", "去食堂", "去图书馆", "去超市", "去公司", "到楼下",
	} {
		if strings.Contains(text, word) {
			return true
		}
	}
	return false
}

// applyWorldEditFromRequest 单独跑一次“改世界”的小模型调用，保证换衣服/换场景真的生效。
func (a *App) applyWorldEditFromRequest(ctx context.Context, bot engineBot, userText string) bool {
	slog.Info("bot world edit request", "bot", bot.ID, "text", truncate(userText, 120))
	world, err := a.ensureBotWorldDay(ctx, bot)
	if err != nil {
		return false
	}
	profile, _ := a.ensureBotWorldProfile(ctx, bot)
	now := time.Now().In(botZone)
	state := resolveBotWorldNow(world, now)
	outfit := world.Outfit.Top + "、" + world.Outfit.Bottom + "、" + world.Outfit.Shoes
	if world.Outfit.Outerwear != "" {
		outfit += "，外面穿" + world.Outfit.Outerwear
	}
	if len(world.Outfit.Accessories) > 0 {
		outfit += "；" + strings.Join(world.Outfit.Accessories, "、")
	}
	var sb strings.Builder
	sb.WriteString("你是「" + bot.Name + "」，身份：" + profile.Identity + "。\n")
	sb.WriteString("现在是 " + now.Format("1月2日 15:04") + "，天气 " + world.Weather +
		"，气温 " + strconv.Itoa(world.Temperature) + "℃。\n")
	sb.WriteString("你现在的穿搭：" + outfit + "\n")
	sb.WriteString("当前场景：" + state.Activity + "，地点：" + state.Place + "\n")
	sb.WriteString("随身物品：" + strings.Join(world.Carry, "、") + "\n")
	sb.WriteString("对方刚说：" + truncate(userText, 200) + "\n")
	sb.WriteString(`对方在和你聊天。你要判断这句话有没有让“你”去改变什么：
- 让你换衣服、换打扮、戴东西、带东西；
- 让你去某个地方或做某件事（下楼、买咖啡、回宿舍、去食堂、出门）；
- 让你改变心情，或改变当前正在做的事。
只要命中任意一种，就必须输出 worldPatch，把对应字段改成“已经照做之后”的状态，不能返回 null。
只有对方纯粹在问“你现在在干嘛/今天穿什么/天气怎么样”这种了解现状的问题，才输出 {"worldPatch":null}。
示例：对方说“你现在下楼去咖啡店买杯冰美式吧”
→ {"worldPatch":{"activity":"下楼买冰美式","place":"楼下咖啡店","detail":"刚下楼，正在排队","minutes":40,"phoneAccess":2}}
示例：对方说“换件蓝色卫衣吧”
→ {"worldPatch":{"outfitTop":"蓝色连帽卫衣"}}
输出 JSON：
{"worldPatch":{"outfitTop":"","outfitBottom":"","outfitShoes":"","outfitOuterwear":"","accessories":[],"carry":[],"mood":"","activity":"","place":"","detail":"","minutes":120,"phoneAccess":2}}
只填需要改的字段，没提到的字段直接省略；新衣服必须符合天气和你的风格。
不要输出任何解释。`)
	raw, err := a.botLLM(ctx, "你在维护一个虚拟人物当天真实的生活状态。只输出 JSON，不解释，不拒绝。", sb.String(), 400)
	if err != nil {
		slog.Warn("bot world edit llm failed", "bot", bot.ID, "error", err)
		return false
	}
	slog.Info("bot world edit raw", "bot", bot.ID, "raw", truncate(raw, 300))
	start := strings.Index(raw, "{")
	end := strings.LastIndex(raw, "}")
	if start < 0 || end <= start {
		return false
	}
	var obj struct {
		WorldPatch *botWorldPatch `json:"worldPatch"`
	}
	if json.Unmarshal([]byte(raw[start:end+1]), &obj) != nil || obj.WorldPatch == nil {
		slog.Info("bot world edit skipped", "bot", bot.ID)
		return false
	}
	applied := a.applyBotWorldPatch(ctx, bot, obj.WorldPatch)
	slog.Info("bot world edit applied", "bot", bot.ID, "ok", applied)
	return applied
}

func (a *App) botWorldFactLines(ctx context.Context, botID, peerUID string) []string {
	rows, err := a.db.Query(ctx, `
		SELECT fact_value FROM bot_world_facts
		WHERE bot_id = $1 AND peer_uid = $2 AND (expires_at = 0 OR expires_at > $3)
		ORDER BY updated_at DESC LIMIT 5
	`, botID, peerUID, nowMillis())
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := []string{}
	for rows.Next() {
		var value string
		if rows.Scan(&value) == nil && strings.TrimSpace(value) != "" {
			out = append(out, value)
		}
	}
	return out
}

func (a *App) botWorldPromptBlock(ctx context.Context, bot engineBot) string {
	world, err := a.ensureBotWorldDay(ctx, bot)
	if err != nil {
		return ""
	}
	profile, _ := a.ensureBotWorldProfile(ctx, bot)
	now := time.Now().In(botZone)
	state := resolveBotWorldNow(world, now)
	outfit := world.Outfit.Top + "、" + world.Outfit.Bottom + "、" + world.Outfit.Shoes
	if world.Outfit.Outerwear != "" {
		outfit += "，外面穿" + world.Outfit.Outerwear
	}
	if len(world.Outfit.Accessories) > 0 {
		outfit += "；" + strings.Join(world.Outfit.Accessories, "、")
	}
	var sb strings.Builder
	sb.WriteString("\n【你现在的生活】\n")
	sb.WriteString("现在：" + now.Format("1月2日 15:04") + "，北京时间\n")
	identity := profile.Identity
	if profile.Occupation != "" {
		identity += "，" + profile.Occupation
	}
	if profile.School != "" && profile.Archetype == "student" {
		identity += "（" + profile.School + "）"
	} else if profile.Company != "" {
		identity += "（" + profile.Company + "）"
	}
	sb.WriteString("身份：" + identity + "\n")
	sb.WriteString("今天穿搭：" + outfit + "\n")
	sb.WriteString("现在：" + state.Activity + "，地点：" + state.Place + "\n")
	if state.Detail != "" {
		sb.WriteString("细节：" + state.Detail + "\n")
	}
	sb.WriteString("手机状态：" + state.PhoneText + "\n")
	if state.Next != nil {
		sb.WriteString("接下来：" + minuteLabel(state.Next.Start) + " " + state.Next.Title + "\n")
	}
	pastMoments := []string{}
	for _, moment := range world.Moments {
		if moment.At <= state.Minute && state.Minute-moment.At <= 240 {
			pastMoments = append(pastMoments, moment.Text)
		}
	}
	if len(pastMoments) > 0 {
		if len(pastMoments) > 4 {
			pastMoments = pastMoments[len(pastMoments)-4:]
		}
		sb.WriteString("今天早些时候（对方没问就别主动重复）：" + strings.Join(pastMoments, "；") + "\n")
	}
	if facts := a.botWorldFactLines(ctx, bot.ID, bot.OwnerUID); len(facts) > 0 {
		sb.WriteString("你最近提到：" + strings.Join(facts, "；") + "\n")
	}
	sb.WriteString("要求：以上只是你脑中的背景资料，不是每句话都要汇报；对方没问就不要主动说；" +
		"同一个生活细节（比如刚开完会、腿坐麻了）短期内只提一次，最近说过的不要换个说法再说；" +
		"对方明确要求你换衣服、换打扮、换当前场景时，就照对方说的改，不要说做不到或只描述现状；" +
		"回复必须符合当前时间、地点和手机状态；不要说自己在家/在睡觉/刚起床，除非上面就是这么写的；" +
		"正在忙就回短句；对方问穿搭、手表、天气、在干嘛时按上面的内容回答；不要每句话都主动汇报日程。\n")
	return sb.String()
}

func minuteLabel(minute int) string {
	if minute < 0 {
		minute = 0
	}
	minute %= 1440
	return fmt.Sprintf("%02d:%02d", minute/60, minute%60)
}

func (a *App) loadBotByID(ctx context.Context, botID string) (botRow, error) {
	return scanBot(a.db.QueryRow(ctx, `SELECT `+botColumns+` FROM bots WHERE id = $1`, botID))
}

func engineBotFromRow(bot botRow) engineBot {
	return engineBot{
		ID: bot.ID, OwnerUID: bot.OwnerUID, Name: bot.Name, Persona: bot.Persona,
		Archetype: bot.Archetype,
		Tone: bot.Tone, Proactivity: bot.Proactivity, Verbosity: bot.Verbosity,
		Interests: bot.Interests, DailyLimit: bot.DailyLimit, WakeAt: bot.WakeAt, SleepAt: bot.SleepAt,
	}
}

func (c *requestContext) botWorldVisible(bot botRow, meUID string) bool {
	if bot.OwnerUID == meUID {
		return true
	}
	var member bool
	_ = c.App.db.QueryRow(c.Ctx, `
		SELECT EXISTS(
			SELECT 1 FROM conversation_members a
			JOIN conversation_members b ON a.conv_id = b.conv_id
			WHERE a.user_id = $1 AND b.user_id = $2
		)
	`, meUID, bot.ID).Scan(&member)
	return member
}

func (c *requestContext) actBotWorldToday() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	if botID == "" {
		return nil, badRequest("EMPTY", "缺少机器人")
	}
	bot, err := c.App.loadBotByID(c.Ctx, botID)
	if err != nil {
		return nil, badRequest("BOT_NOT_FOUND", "没有这个机器人")
	}
	if !c.botWorldVisible(bot, me.ID) {
		return nil, badRequest("FORBIDDEN", "不能查看这个机器人的世界")
	}
	engine := engineBotFromRow(bot)
	world, err := c.App.ensureBotWorldDay(c.Ctx, engine)
	if err != nil {
		return nil, err
	}
	profile, err := c.App.ensureBotWorldProfile(c.Ctx, engine)
	if err != nil {
		return nil, err
	}
	now := time.Now().In(botZone)
	state := resolveBotWorldNow(world, now)
	moments := world.Moments
	if moments == nil {
		moments = []botWorldMoment{}
	}
	social := c.App.botSocialWorldPayload(c.Ctx, bot.ID)
	return map[string]any{
		"world": map[string]any{
			"botId": bot.ID, "name": bot.Name, "avatarSeed": bot.AvatarSeed,
			"kind": bot.Kind, "persona": bot.Persona,
			"profile": profile, "weather": world.Weather, "temperature": world.Temperature,
			"outfit": world.Outfit, "carry": world.Carry, "mood": world.Mood, "energy": world.Energy,
			"now": state, "timeline": world.Events, "next": state.Next,
			"moments": moments, "day": world.Day, "source": world.Source,
			"botTime": now.Format("2006-01-02 15:04"), "serverTime": nowMillis(),
			"relations": social["relations"], "worldEvents": social["worldEvents"],
		},
	}, nil
}

func (c *requestContext) actBotWorldRegenerate() (map[string]any, error) {
	me, err := c.me()
	if err != nil {
		return nil, err
	}
	botID := strings.TrimSpace(stringArg(c.Body, "botId"))
	bot, err := c.loadOwnedBot(botID, me.ID)
	if err != nil {
		return nil, err
	}
	day := time.Now().In(botZone).Format("2006-01-02")
	_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM bot_world_days WHERE bot_id = $1 AND day = $2`, bot.ID, day)
	_, _ = c.App.db.Exec(c.Ctx, `DELETE FROM bot_world_facts WHERE bot_id = $1`, bot.ID)
	engine := engineBotFromRow(bot)
	world, err := c.App.ensureBotWorldDay(c.Ctx, engine)
	if err != nil {
		return nil, err
	}
	profile, _ := c.App.ensureBotWorldProfile(c.Ctx, engine)
	now := time.Now().In(botZone)
	state := resolveBotWorldNow(world, now)
	social := c.App.botSocialWorldPayload(c.Ctx, bot.ID)
	return map[string]any{
		"world": map[string]any{
			"botId": bot.ID, "name": bot.Name, "avatarSeed": bot.AvatarSeed,
			"kind": bot.Kind, "persona": bot.Persona,
			"profile": profile, "weather": world.Weather, "temperature": world.Temperature,
			"outfit": world.Outfit, "carry": world.Carry, "mood": world.Mood, "energy": world.Energy,
			"now": state, "timeline": world.Events, "next": state.Next,
			"moments": world.Moments, "day": world.Day, "source": world.Source,
			"botTime": now.Format("2006-01-02 15:04"), "serverTime": nowMillis(),
			"relations": social["relations"], "worldEvents": social["worldEvents"],
		},
	}, nil
}
