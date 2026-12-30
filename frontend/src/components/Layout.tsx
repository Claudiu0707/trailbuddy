import Add from '@mui/icons-material/Add'
import AdminPanelSettings from '@mui/icons-material/AdminPanelSettings'
import Article from '@mui/icons-material/Article'
import Backpack from '@mui/icons-material/Backpack'
import DynamicFeed from '@mui/icons-material/DynamicFeed'
import Group from '@mui/icons-material/Group'
import MapIcon from '@mui/icons-material/Map'
import MenuIcon from '@mui/icons-material/Menu'
import MenuBook from '@mui/icons-material/MenuBook'
import Notifications from '@mui/icons-material/Notifications'
import Phone from '@mui/icons-material/Phone'
import Search from '@mui/icons-material/Search'
import Terrain from '@mui/icons-material/Terrain'
import WarningAmber from '@mui/icons-material/WarningAmber'
import { Alert, AppBar, Badge, Box, Button, ButtonBase, Drawer, IconButton, InputAdornment, List, ListItemButton, ListItemIcon, ListItemText, Menu, MenuItem, Stack, TextField, Toolbar, Typography } from '@mui/material'
import { useState, type ReactNode } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useBuddies, useHazards, useNotifications } from '../hooks'
import { formatDate, SALVAMONT } from '../labels'
import { useSession } from '../session'
import { UserAvatar } from './common'
import { AdventureDialog, BlogDialog, FeedPostDialog, ReportDialog } from './dialogs'

const WIDTH = 256
type Open = 'report' | 'post' | 'blog' | 'adventure' | null

function NavItem({ to, icon, label, badge = 0, onClick }: { to: string; icon: ReactNode; label: string; badge?: number; onClick: () => void }) {
  return (
    <ListItemButton component={NavLink} to={to} end={to === '/'} onClick={onClick}
      sx={{ borderRadius: 2, mb: 0.25, '&.active': { bgcolor: 'primary.main', color: '#fff', '& .MuiListItemIcon-root': { color: '#fff' }, '&:hover': { bgcolor: 'primary.dark' } } }}>
      <ListItemIcon sx={{ minWidth: 40 }}><Badge badgeContent={badge} color="error" max={99}>{icon}</Badge></ListItemIcon>
      <ListItemText primary={label} />
    </ListItemButton>
  )
}

export function Layout() {
  const { me, canWrite, isModerator, signOut } = useSession()
  const navigate = useNavigate()
  const [drawer, setDrawer] = useState(false)
  const [open, setOpen] = useState<Open>(null)
  const [createMenu, setCreateMenu] = useState<HTMLElement | null>(null)
  const [userMenu, setUserMenu] = useState<HTMLElement | null>(null)
  const [query, setQuery] = useState('')
  const unread = useNotifications().data?.unread ?? 0
  const hazards = useHazards().data?.length ?? 0
  const requests = useBuddies().data?.incoming.length ?? 0

  const close = () => setDrawer(false)
  const start = (what: Open) => { setCreateMenu(null); if (me) setOpen(what); else navigate('/login') }

  const sidebar = (
    <Stack sx={{ height: '100%', p: 1.5 }}>
      <Stack component={Link} to="/" direction="row" spacing={1} onClick={close} sx={{ alignItems: 'center', px: 1, py: 1.5, color: 'primary.main', textDecoration: 'none' }}>
        <Terrain fontSize="large" /><Typography sx={{ fontWeight: 800, fontSize: '1.35rem' }}>TrailBuddy</Typography>
      </Stack>
      <List component="nav" aria-label="Main" sx={{ flex: 1, overflowY: 'auto' }}>
        <NavItem to="/" icon={<DynamicFeed />} label="Feed" onClick={close} />
        <NavItem to="/trails" icon={<Terrain />} label="Explore Trails" onClick={close} />
        <NavItem to="/safety" icon={<MapIcon />} label="Safety Map" badge={hazards} onClick={close} />
        <NavItem to="/adventures" icon={<Backpack />} label="Adventures" onClick={close} />
        <NavItem to="/blogs" icon={<Article />} label="Blogs" onClick={close} />
        <NavItem to="/buddies" icon={<Group />} label="Trail Buddies" badge={requests} onClick={close} />
        <NavItem to="/notifications" icon={<Notifications />} label="Notifications" badge={unread} onClick={close} />
        <NavItem to="/guides" icon={<MenuBook />} label="Survival Guides" onClick={close} />
        {isModerator && <NavItem to="/admin" icon={<AdminPanelSettings />} label="Moderation" onClick={close} />}
      </List>
      <Box component="a" href={`tel:${SALVAMONT.replaceAll(' ', '')}`} sx={{ display: 'block', bgcolor: 'error.main', color: '#fff', borderRadius: 2, p: 1.5, mb: 1, textDecoration: 'none', '&:hover': { bgcolor: 'error.dark' } }}>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}><Phone fontSize="small" /><Typography variant="body2">Salvamont, mountain rescue</Typography></Stack>
        <Typography sx={{ fontWeight: 800, fontSize: '1.3rem' }}>{SALVAMONT}</Typography>
      </Box>
      {me ? (
        <ButtonBase onClick={(e) => setUserMenu(e.currentTarget)} sx={{ borderRadius: 2, p: 1, justifyContent: 'flex-start', gap: 1.5, textAlign: 'left' }}>
          <UserAvatar user={me} size={36} />
          <Box sx={{ minWidth: 0 }}><Typography noWrap sx={{ fontWeight: 600 }}>{me.displayName}</Typography><Typography variant="body2" color="text.secondary" noWrap>@{me.username}</Typography></Box>
        </ButtonBase>
      ) : <Button component={Link} to="/login" variant="outlined" onClick={close}>Sign in</Button>}
    </Stack>
  )

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh' }}>
      <Drawer variant="permanent" sx={{ display: { xs: 'none', md: 'block' }, width: WIDTH, flexShrink: 0, '& .MuiDrawer-paper': { width: WIDTH } }}>{sidebar}</Drawer>
      <Drawer open={drawer} onClose={close} sx={{ display: { md: 'none' }, '& .MuiDrawer-paper': { width: WIDTH } }}>{sidebar}</Drawer>
      <Box sx={{ flex: 1, minWidth: 0 }}>
        <AppBar position="sticky" color="inherit" elevation={0} sx={{ borderBottom: 1, borderColor: 'divider' }}>
          <Toolbar sx={{ gap: 1 }}>
            <IconButton onClick={() => setDrawer(true)} aria-label="Open menu" sx={{ display: { md: 'none' } }}><MenuIcon /></IconButton>
            <Box component="form" role="search" sx={{ flex: 1, maxWidth: 480 }} onSubmit={(e) => { e.preventDefault(); if (query.trim()) navigate(`/search?q=${encodeURIComponent(query.trim())}`) }}>
              <TextField placeholder="Search trails, places and people" value={query} onChange={(e) => setQuery(e.target.value)}
                slotProps={{ htmlInput: { 'aria-label': 'Search', maxLength: 80 }, input: { startAdornment: <InputAdornment position="start"><Search /></InputAdornment> } }} />
            </Box>
            <Box sx={{ flex: 1, display: { xs: 'none', sm: 'block' } }} />
            <Button color="warning" variant="contained" disabled={me !== null && !canWrite} onClick={() => start('report')} startIcon={<WarningAmber />} aria-label="Report hazard"
              sx={{ whiteSpace: 'nowrap', minWidth: 0, '& .MuiButton-startIcon': { mr: { xs: 0, sm: 1 }, ml: 0 } }}>
              <Box component="span" sx={{ display: { xs: 'none', sm: 'inline' } }}>Report hazard</Box>
            </Button>
            <Button variant="contained" disabled={me !== null && !canWrite} onClick={(e) => setCreateMenu(e.currentTarget)} startIcon={<Add />} aria-label="Create" aria-haspopup="menu"
              sx={{ minWidth: 0, '& .MuiButton-startIcon': { mr: { xs: 0, sm: 1 }, ml: 0 } }}>
              <Box component="span" sx={{ display: { xs: 'none', sm: 'inline' } }}>Create</Box>
            </Button>
            <IconButton component={Link} to="/notifications" aria-label={`Notifications, ${unread} unread`}><Badge badgeContent={unread} color="error"><Notifications /></Badge></IconButton>
          </Toolbar>
        </AppBar>
        <Box component="main" sx={{ p: { xs: 2, md: 3 }, maxWidth: 1400, mx: 'auto' }}>
          {me && me.accountStatus !== 'ACTIVE' && (
            <Alert severity="error" sx={{ mb: 2 }} action={<Button color="inherit" component={Link} to="/account/decisions">Appeal</Button>}>
              {me.accountStatus === 'RESTRICTED' ? `Your account is read-only until ${formatDate(me.restrictionUntil!)}.`
                : me.accountStatus === 'TEMP_BANNED' ? `Your account is banned until ${formatDate(me.banUntil!)}.` : 'Your account is banned.'}
              {me.banReason && ` Reason: ${me.banReason}`}
            </Alert>
          )}
          <Outlet />
        </Box>
      </Box>
      <Menu anchorEl={createMenu} open={createMenu !== null} onClose={() => setCreateMenu(null)}>
        <MenuItem onClick={() => start('post')}>Post</MenuItem>
        <MenuItem onClick={() => start('blog')}>Blog post</MenuItem>
        <MenuItem onClick={() => start('adventure')}>Adventure</MenuItem>
        <MenuItem onClick={() => start('report')}>Hazard or wildlife report</MenuItem>
      </Menu>
      <Menu anchorEl={userMenu} open={userMenu !== null} onClose={() => setUserMenu(null)} onClick={() => { setUserMenu(null); close() }}>
        <MenuItem component={Link} to={`/users/${me?.username}`}>My profile</MenuItem>
        <MenuItem component={Link} to="/account/decisions">Moderation decisions</MenuItem>
        <MenuItem onClick={() => void signOut().then(() => navigate('/'))}>Sign out</MenuItem>
      </Menu>
      {open === 'report' && <ReportDialog onClose={() => setOpen(null)} />}
      {open === 'post' && <FeedPostDialog onClose={() => setOpen(null)} />}
      {open === 'blog' && <BlogDialog onClose={() => setOpen(null)} />}
      {open === 'adventure' && <AdventureDialog onClose={() => setOpen(null)} />}
    </Box>
  )
}
